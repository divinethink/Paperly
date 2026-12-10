package com.paperly.app.data.librarysync

import com.paperly.app.data.sync.drive.DriveEndpoints
import com.paperly.app.data.sync.drive.DriveException
import com.paperly.app.data.sync.drive.DriveFailure
import com.paperly.app.data.sync.drive.DriveFile
import com.paperly.app.data.sync.drive.Http
import com.paperly.app.data.sync.drive.bodyText
import com.paperly.app.data.sync.drive.driveFileOf
import com.paperly.app.data.sync.drive.exchange
import com.paperly.app.data.sync.drive.failure
import com.paperly.app.data.sync.drive.openConnection
import java.io.File
import java.net.URLEncoder
import org.json.JSONArray
import org.json.JSONObject

internal const val DRIVE_LIBRARY_FOLDER = "Paperly Library"

/** App property that marks a Drive file as the book with this document id. */
internal const val PROP_BOOK = "documentId"

/** App property that marks a Drive file as the highlights/bookmarks list of the book with this document id. */
internal const val PROP_MARKS = "marksFor"

private const val FOLDER_MIME = "application/vnd.google-apps.folder"
private const val JSON_UTF8 = "application/json; charset=UTF-8"
private const val FOLDER_PAGE = 100
private val SAFE_DRIVE_ID = Regex("[A-Za-z0-9_-]{1,200}")

/**
 * Blocking Drive REST calls for the visible "Paperly Library" folder (callers run them on Dispatchers.IO).
 * With the drive.file scope these queries only ever see files Paperly created itself. A book is found again by its
 * `documentId` app property, so no Drive id has to be stored anywhere. Inputs (document id, sha256, name) must be
 * validated by the caller: they go into a JSON body and a query.
 */
internal class LibraryDriveApi(private val endpoints: DriveEndpoints) {

    fun findFolder(token: String): String? {
        val query = enc("name='$DRIVE_LIBRARY_FOLDER' and mimeType='$FOLDER_MIME' and trashed=false")
        val url = "${endpoints.api}/files?spaces=drive&q=$query&fields=${enc("files(id)")}&pageSize=1"
        val connection = openConnection(url, "GET", token)
        return exchange(connection) { code ->
            if (code != Http.OK) throw connection.failure(code)
            JSONObject(connection.bodyText()).optJSONArray("files")?.optJSONObject(0)?.optString("id")
                ?.takeIf { SAFE_DRIVE_ID.matches(it) }
        }
    }

    fun createFolder(token: String): String {
        val connection = openConnection("${endpoints.api}/files?fields=id", "POST", token)
        val body = """{"name":"$DRIVE_LIBRARY_FOLDER","mimeType":"$FOLDER_MIME"}""".toByteArray(Charsets.UTF_8)
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", JSON_UTF8)
        connection.setFixedLengthStreamingMode(body.size)
        return exchange(connection, write = { it.write(body) }) { code ->
            if (code != Http.OK) throw connection.failure(code)
            JSONObject(connection.bodyText()).optString("id").takeIf { SAFE_DRIVE_ID.matches(it) }
                ?: throw DriveException(DriveFailure.RETRY, "response without id")
        }
    }

    /**
     * The copies of [documentId] inside [folderId] (at most [LISTED_PAGE]; a full page may hide more). [key] says
     * which kind: the book itself ([PROP_BOOK]) or its marks list ([PROP_MARKS]).
     */
    fun findCopies(token: String, folderId: String, documentId: String, key: String = PROP_BOOK): List<DriveFile> {
        require(SAFE_DRIVE_ID.matches(folderId) && (key == PROP_BOOK || key == PROP_MARKS))
        val query = enc(
            "'$folderId' in parents and appProperties has { key='$key' and value='$documentId' } " +
                "and trashed=false",
        )
        val fields = enc("files(id,size,sha256Checksum,md5Checksum)")
        val url = "${endpoints.api}/files?spaces=drive&q=$query&fields=$fields&pageSize=$LISTED_PAGE"
        val connection = openConnection(url, "GET", token)
        return exchange(connection) { code ->
            if (code != Http.OK) throw connection.failure(code)
            val files = JSONObject(connection.bodyText()).optJSONArray("files")
            if (files == null) emptyList() else List(files.length()) { driveFileOf(files.getJSONObject(it)) }
        }
    }

    /** Starts a resumable upload of a new file inside [folderId]; returns the session URL (a secret, never log it). */
    fun createSession(token: String, request: UploadRequest): String {
        require(SAFE_DRIVE_ID.matches(request.folderId))
        val connection = openConnection("${endpoints.upload}/files?uploadType=resumable&fields=id", "POST", token)
        val body = metadataJson(request).toByteArray(Charsets.UTF_8)
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", JSON_UTF8)
        connection.setRequestProperty("X-Upload-Content-Type", request.mime)
        connection.setRequestProperty("X-Upload-Content-Length", request.size.toString())
        connection.setFixedLengthStreamingMode(body.size)
        return exchange(connection, write = { it.write(body) }) { code ->
            if (code != Http.OK) throw connection.failure(code)
            connection.getHeaderField("Location")?.takeIf { it.startsWith(endpoints.upload) }
                ?: throw DriveException(DriveFailure.RETRY, "no upload session")
        }
    }

    /** One page of everything inside [folderId] (the books and their marks lists), 100 files at most. */
    fun listFolder(token: String, folderId: String, pageToken: String?): FolderPage {
        require(SAFE_DRIVE_ID.matches(folderId))
        val fields = enc("nextPageToken,files(id,name,description,size,sha256Checksum,md5Checksum,appProperties)")
        val query = enc("'$folderId' in parents and trashed=false")
        val more = pageToken?.takeIf { SAFE_PAGE_TOKEN.matches(it) }?.let { "&pageToken=${enc(it)}" }.orEmpty()
        val url = "${endpoints.api}/files?spaces=drive&q=$query&fields=$fields&pageSize=$FOLDER_PAGE$more"
        val connection = openConnection(url, "GET", token)
        return exchange(connection) { code ->
            if (code != Http.OK) throw connection.failure(code)
            val root = JSONObject(connection.bodyText())
            val array = root.optJSONArray("files")
            val files = if (array == null) emptyList() else List(array.length()) { listedFile(array.getJSONObject(it)) }
            FolderPage(
                files = files,
                next = root.optString("nextPageToken").ifEmpty { null },
            )
        }
    }

    private fun listedFile(json: JSONObject): ListedFile {
        val props = json.optJSONObject("appProperties")
        val properties = props?.keys()?.asSequence()?.associateWith { props.optString(it) }.orEmpty()
        return ListedFile(driveFileOf(json), json.optString("name"), json.optString("description"), properties)
    }

    private fun metadataJson(request: UploadRequest): String {
        val json = JSONObject()
        json.put("name", request.name)
        json.put("parents", JSONArray().put(request.folderId))
        json.put("appProperties", JSONObject(request.properties))
        request.description?.let { json.put("description", it) }
        return json.toString()
    }
}

private val SAFE_PAGE_TOKEN = Regex("[A-Za-z0-9_=./~+-]{1,2000}")

/** A file as listed in the folder: what it is is told by its name and app properties. */
internal class ListedFile(
    val file: DriveFile,
    val name: String,
    val description: String,
    val properties: Map<String, String>,
)

internal class FolderPage(val files: List<ListedFile>, val next: String?)

/** What a new Drive file needs. The name is built from the validated document id and a fixed extension. */
internal class UploadRequest(
    val folderId: String,
    val name: String,
    val mime: String,
    val file: File,
    val properties: Map<String, String>,
    val description: String? = null,
) {
    val size: Long get() = file.length()
    val sha256: String get() = properties.getValue("sha256")

    companion object {
        /** A book; [title] travels in the description so another device can name it. */
        fun book(folderId: String, documentId: String, file: File, sha256: String, title: String) = UploadRequest(
            folderId = folderId,
            name = "$documentId.${file.extension.ifEmpty { "bin" }}",
            mime = mimeFor(file),
            file = file,
            properties = mapOf(PROP_BOOK to documentId, "sha256" to sha256),
            description = JSONObject().put("title", title).toString(),
        )

        /** The marks list of a book (a small JSON file). */
        fun marks(folderId: String, documentId: String, file: File, sha256: String) = UploadRequest(
            folderId = folderId,
            name = "$documentId.marks.json",
            mime = "application/json",
            file = file,
            properties = mapOf(PROP_MARKS to documentId, "sha256" to sha256),
        )
    }
}

private fun mimeFor(file: File): String = when (file.extension.lowercase()) {
    "pdf" -> "application/pdf"
    "epub" -> "application/epub+zip"
    else -> "application/octet-stream"
}

private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
