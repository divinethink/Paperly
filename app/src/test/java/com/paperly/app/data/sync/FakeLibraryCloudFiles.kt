package com.paperly.app.data.sync

import com.paperly.app.domain.sync.CloudBook
import com.paperly.app.domain.sync.CloudMarks
import com.paperly.app.domain.sync.DownloadTarget
import com.paperly.app.domain.sync.FileSyncResult
import com.paperly.app.domain.sync.LibraryCloudFiles
import com.paperly.app.domain.sync.LibraryListing
import com.paperly.app.domain.sync.RemoteResult
import java.io.ByteArrayInputStream
import java.io.File

/** Records what the book sync would send and serves [listing], [contents] (by file id) and [marks]. */
internal class FakeLibraryCloudFiles(var result: RemoteResult = RemoteResult.OK) : LibraryCloudFiles {
    val puts = mutableListOf<String>()
    val deletes = mutableListOf<String>()
    val markPuts = mutableListOf<String>()
    var listing = LibraryListing(RemoteResult.OK)
    val contents = mutableMapOf<String, ByteArray>()
    val marks = mutableMapOf<String, String>()

    override suspend fun put(documentId: String, file: File, sha256: String, title: String): RemoteResult {
        puts += "$documentId:$sha256:$title"
        return result
    }

    override suspend fun delete(documentId: String): RemoteResult {
        deletes += documentId
        return result
    }

    override suspend fun list(): LibraryListing = listing

    override suspend fun download(book: CloudBook, target: DownloadTarget): FileSyncResult {
        val bytes = contents[book.fileId] ?: return FileSyncResult.NotFound
        val stored = target.store(ByteArrayInputStream(bytes))
        if (stored == book.sha256) return FileSyncResult.Done(book.fileId)
        target.discard()
        return FileSyncResult.Retry
    }

    override suspend fun putMarks(documentId: String, json: String): RemoteResult {
        markPuts += documentId
        return result
    }

    override suspend fun getMarks(documentId: String): CloudMarks = CloudMarks(RemoteResult.OK, marks[documentId])
}
