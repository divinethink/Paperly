package com.paperly.app.data.librarysync

import com.paperly.app.core.file.SAFE_DOCUMENT_ID
import com.paperly.app.data.backup.GoogleDriveFileAuth
import com.paperly.app.data.sync.drive.DriveEndpoints
import com.paperly.app.data.sync.drive.DriveException
import com.paperly.app.data.sync.drive.DriveFailure
import com.paperly.app.data.sync.drive.DriveFileApi
import com.paperly.app.data.sync.drive.digestOf
import com.paperly.app.data.sync.drive.io
import com.paperly.app.domain.auth.DriveToken
import com.paperly.app.domain.sync.CloudBook
import com.paperly.app.domain.sync.CloudMarks
import com.paperly.app.domain.sync.DownloadTarget
import com.paperly.app.domain.sync.FileSyncResult
import com.paperly.app.domain.sync.LibraryCloudFiles
import com.paperly.app.domain.sync.LibraryListing
import com.paperly.app.domain.sync.RemoteResult
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException

private val SHA256_HEX = Regex("[0-9a-f]{64}")
private const val MAX_MARKS_BYTES = 8L * 1024 * 1024

/**
 * The Library's books in the Drive folder "Paperly Library" (drive.file scope). Every book is found again by its
 * `documentId` app property, so no Drive id has to be stored on the phone.
 */
@Singleton
class LibraryDriveStore @Inject constructor(
    private val driveAuth: GoogleDriveFileAuth,
) : LibraryCloudFiles {
    private val chunks = DriveFileApi(DriveEndpoints.PRODUCTION)
    private val api = LibraryDriveApi(DriveEndpoints.PRODUCTION)
    private val uploader = LibraryDriveUploader(api, chunks)

    override suspend fun put(documentId: String, file: File, sha256: String, title: String): RemoteResult {
        val valid = SAFE_DOCUMENT_ID.matches(documentId) && SHA256_HEX.matches(sha256) &&
            file.isFile && file.length() > 0
        return if (valid) {
            withToken {
                val request = UploadRequest.book("", documentId, file, sha256, title.take(MAX_TITLE))
                uploader.put(it, request, PROP_BOOK, documentId)
            }
        } else {
            RemoteResult.DENIED
        }
    }

    override suspend fun delete(documentId: String): RemoteResult {
        if (!SAFE_DOCUMENT_ID.matches(documentId)) return RemoteResult.DENIED
        return withToken { token ->
            val folder = io { api.findFolder(token) } ?: return@withToken RemoteResult.OK
            val book = uploader.deleteAll(token, folder, documentId, PROP_BOOK)
            val marks = uploader.deleteAll(token, folder, documentId, PROP_MARKS)
            if (book && marks) RemoteResult.OK else RemoteResult.RETRY
        }
    }

    override suspend fun list(): LibraryListing {
        var listing = LibraryListing(RemoteResult.OK)
        val result = withToken { token ->
            listing = io { listBooks(api, token) }
            RemoteResult.OK
        }
        return if (result == RemoteResult.OK) listing else LibraryListing(result)
    }

    override suspend fun download(book: CloudBook, target: DownloadTarget): FileSyncResult {
        var outcome: FileSyncResult = FileSyncResult.Retry
        val result = withToken { token ->
            val stored = io { chunks.openMedia(token, book.fileId).use { target.store(it) } }
            outcome = if (stored.equals(book.sha256, ignoreCase = true)) {
                FileSyncResult.Done(book.fileId)
            } else {
                target.discard() // damaged on the way: nothing from this attempt is kept
                FileSyncResult.Retry
            }
            RemoteResult.OK
        }
        return when (result) {
            RemoteResult.OK -> outcome
            RemoteResult.DEFERRED -> FileSyncResult.NeedsConsent
            RemoteResult.DENIED, RemoteResult.CONFLICT -> FileSyncResult.Denied
            RemoteResult.RETRY -> FileSyncResult.Retry
        }
    }

    override suspend fun putMarks(documentId: String, json: String): RemoteResult {
        if (!SAFE_DOCUMENT_ID.matches(documentId)) return RemoteResult.DENIED
        val file = io { File.createTempFile("marks", ".json").apply { writeText(json) } }
        return try {
            val sha = io { digestOf(file, "SHA-256") }
            withToken {
                val request = UploadRequest.marks("", documentId, file, sha)
                uploader.put(it, request, PROP_MARKS, documentId)
            }
        } finally {
            file.delete()
        }
    }

    override suspend fun getMarks(documentId: String): CloudMarks {
        if (!SAFE_DOCUMENT_ID.matches(documentId)) return CloudMarks(RemoteResult.DENIED)
        var text: String? = null
        val result = withToken { token ->
            text = io { readMarks(token, documentId) }
            RemoteResult.OK
        }
        return CloudMarks(result, text.takeIf { result == RemoteResult.OK })
    }

    private fun readMarks(token: String, documentId: String): String? {
        val folder = api.findFolder(token) ?: return null
        val copy = api.findCopies(token, folder, documentId, PROP_MARKS).firstOrNull()
        return if (copy == null || (copy.size ?: 0L) > MAX_MARKS_BYTES) {
            null
        } else {
            chunks.openMedia(token, copy.id).use { it.readBytes().toString(Charsets.UTF_8) }
        }
    }

    private suspend fun withToken(block: suspend (String) -> RemoteResult): RemoteResult =
        when (val token = driveAuth.token()) {
            is DriveToken.Ready -> guarded(token.value, block)
            is DriveToken.NeedsConsent -> RemoteResult.DEFERRED
            DriveToken.Unavailable -> RemoteResult.RETRY
        }

    private suspend fun guarded(token: String, block: suspend (String) -> RemoteResult): RemoteResult = try {
        block(token)
    } catch (e: DriveException) {
        when (e.failure) {
            DriveFailure.AUTH_EXPIRED -> {
                driveAuth.invalidate(token)
                RemoteResult.RETRY
            }
            DriveFailure.NEEDS_CONSENT -> RemoteResult.DEFERRED
            DriveFailure.DENIED -> RemoteResult.DENIED
            DriveFailure.NOT_FOUND, DriveFailure.SESSION_LOST, DriveFailure.RETRY -> RemoteResult.RETRY
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        RemoteResult.RETRY
    }

    private companion object {
        const val MAX_TITLE = 300
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class LibraryDriveModule {
    @Binds
    abstract fun bindLibraryCloudFiles(impl: LibraryDriveStore): LibraryCloudFiles
}
