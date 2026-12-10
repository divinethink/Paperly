package com.paperly.app.data.librarysync

import com.paperly.app.core.file.SAFE_DOCUMENT_ID
import com.paperly.app.core.model.DocumentType
import com.paperly.app.domain.sync.CloudBook
import com.paperly.app.domain.sync.LibraryListing
import com.paperly.app.domain.sync.RemoteResult
import org.json.JSONException
import org.json.JSONObject

private const val MAX_PAGES = 50 // 5000 files; a longer folder is never treated as "complete"
private val SHA256_HEX = Regex("[0-9a-f]{64}")
private val SAFE_FILE_ID = Regex("[A-Za-z0-9_-]{1,200}")

/** Reads the whole folder (blocking; run on Dispatchers.IO). Files that are not Paperly books are skipped. */
internal fun listBooks(api: LibraryDriveApi, token: String): LibraryListing {
    val folder = api.findFolder(token) ?: return LibraryListing(RemoteResult.OK)
    val books = LinkedHashMap<String, CloudBook>()
    var pageToken: String? = null
    var pages = 0
    do {
        val page = api.listFolder(token, folder, pageToken)
        page.files.mapNotNull { bookOf(it) }.forEach { books.putIfAbsent(it.documentId, it) }
        pageToken = page.next
        pages++
    } while (pageToken != null && pages < MAX_PAGES)
    return LibraryListing(RemoteResult.OK, books.values.toList(), complete = pageToken == null)
}

private fun bookOf(listed: ListedFile): CloudBook? {
    val id = listed.properties[PROP_BOOK] ?: return null
    val type = when (listed.name.substringAfterLast('.', "").lowercase()) {
        "pdf" -> DocumentType.PDF
        "epub" -> DocumentType.EPUB
        else -> return null
    }
    val sha = (listed.file.sha256 ?: listed.properties["sha256"])?.lowercase()
    val valid = SAFE_DOCUMENT_ID.matches(id) && sha != null && SHA256_HEX.matches(sha) &&
        SAFE_FILE_ID.matches(listed.file.id) && (listed.file.size ?: -1L) > 0
    return if (valid) {
        CloudBook(id, titleOf(listed.description, id), type, listed.file.size ?: 0L, sha.orEmpty(), listed.file.id)
    } else {
        null
    }
}

private fun titleOf(description: String, fallback: String): String = try {
    JSONObject(description).optString("title").trim().ifEmpty { fallback }
} catch (e: JSONException) {
    fallback
}
