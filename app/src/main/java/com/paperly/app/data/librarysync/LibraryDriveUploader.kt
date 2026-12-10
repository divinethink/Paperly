package com.paperly.app.data.librarysync

import com.paperly.app.data.sync.drive.ChunkResult
import com.paperly.app.data.sync.drive.DriveException
import com.paperly.app.data.sync.drive.DriveFailure
import com.paperly.app.data.sync.drive.DriveFile
import com.paperly.app.data.sync.drive.DriveFileApi
import com.paperly.app.data.sync.drive.digestOf
import com.paperly.app.data.sync.drive.io
import com.paperly.app.data.sync.drive.matches
import com.paperly.app.domain.sync.RemoteResult
import java.io.File
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

private const val MAX_STALLS = 3
internal const val LISTED_PAGE = 10 // a full page of copies may hide more: look again next time

/**
 * Puts a file into the "Paperly Library" folder. A new copy is uploaded and checked (size and hash) before older
 * copies of the same file are removed, so a failed upload never costs the copy that is already there.
 */
internal class LibraryDriveUploader(private val api: LibraryDriveApi, private val chunks: DriveFileApi) {

    /** [key] = which kind of file ([PROP_BOOK] or [PROP_MARKS]); [id] = the document id it belongs to. */
    suspend fun put(token: String, request: UploadRequest, key: String, id: String): RemoteResult {
        val file = request.file
        // The local file must still be what the caller says it is (a write may be in progress): try again later.
        if (!io { digestOf(file, "SHA-256") }.equals(request.sha256, ignoreCase = true)) return RemoteResult.RETRY
        val folder = io { api.findFolder(token) ?: api.createFolder(token) }
        val old = io { api.findCopies(token, folder, id, key) }
        val (good, others) = old.partition { it.isCopyOf(file, request.sha256) }
        if (good.isEmpty()) return replaceCopies(token, request.inFolder(folder), old)
        removeAll(token, others) // an identical copy is already there: only tidy the extras
        return RemoteResult.OK
    }

    /** Removes every copy of [id] of this [key]; false = a full page was seen, so more may be left. */
    suspend fun deleteAll(token: String, folder: String, id: String, key: String): Boolean {
        val found = io { api.findCopies(token, folder, id, key) }
        removeAll(token, found)
        return found.size < LISTED_PAGE
    }

    /** Uploads a new copy, checks it, and only then removes the [old] ones. */
    private suspend fun replaceCopies(token: String, request: UploadRequest, old: List<DriveFile>): RemoteResult {
        val file = request.file
        val sent = sendAll(io { api.createSession(token, request) }, file)
        if (!io { chunks.getFile(token, sent.id) }.isCopyOf(file, request.sha256)) {
            runCatching { io { chunks.deleteFile(token, sent.id) } }
            return RemoteResult.RETRY
        }
        removeAll(token, old) // the new copy is verified: now (and only now) the older ones go
        return if (old.size >= LISTED_PAGE) RemoteResult.RETRY else RemoteResult.OK
    }

    private suspend fun removeAll(token: String, copies: List<DriveFile>) {
        copies.forEach { copy -> runCatching { io { chunks.deleteFile(token, copy.id) } } }
    }

    /** Sends the file chunk by chunk until Drive reports it complete. Cancellation is honoured between chunks. */
    private suspend fun sendAll(url: String, file: File): DriveFile {
        val size = file.length()
        var offset = 0L
        var stalls = 0
        while (true) {
            currentCoroutineContext().ensureActive()
            when (val result = io { chunks.putChunk(url, file, offset, size) }) {
                is ChunkResult.Complete -> return result.file
                is ChunkResult.Continue -> {
                    stalls = if (result.next > offset) 0 else stalls + 1
                    if (stalls >= MAX_STALLS || result.next >= size) throw DriveException(DriveFailure.RETRY, "stuck")
                    offset = result.next
                }
            }
        }
    }
}

private fun UploadRequest.inFolder(folder: String) =
    UploadRequest(folder, name, mime, file, properties, description)

private fun DriveFile.isCopyOf(file: File, sha256: String): Boolean =
    matches(file.length(), sha256) { digestOf(file, "MD5") }
