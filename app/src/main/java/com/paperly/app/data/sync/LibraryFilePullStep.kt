package com.paperly.app.data.sync

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.paperly.app.core.database.DocumentEntity
import com.paperly.app.domain.sync.CloudBook
import com.paperly.app.domain.sync.DownloadTarget
import com.paperly.app.domain.sync.FileSyncResult
import com.paperly.app.domain.sync.LibraryCloudFiles
import com.paperly.app.domain.sync.LibraryListing
import com.paperly.app.domain.sync.RemoteResult
import com.paperly.app.domain.sync.SyncQueue
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

private const val COPY_SUFFIX = " (অন্য ডিভাইসের কপি)"

/**
 * Brings the cloud's books to this device (book sync switched on): a new book is downloaded and added with the
 * same document id; a newer file from the other device replaces the local one only after it was verified; when
 * both devices changed the same book, both versions are kept (the other one as a separate copy); a book the other
 * device deleted goes to Trash here. A book that is only missing in the cloud because it was not uploaded yet is
 * never taken for deleted: only books this device has seen in the cloud before can be.
 * Returns false when it stopped early (offline, or Drive access still to be allowed): run again later.
 */
@Singleton
class LibraryFilePullStep @Inject constructor(
    private val cloud: LibraryCloudFiles,
    private val local: LibraryLocalBooks,
    private val base: LibraryBase,
    private val queue: SyncQueue,
    private val settings: DataStore<Preferences>,
) {
    suspend fun pull(uid: String): Boolean {
        if (settings.data.first()[SyncPrefs.LIBRARY_FILES] != true) return true
        val listing = cloud.list()
        return when (listing.result) {
            RemoteResult.OK -> sync(uid, listing)
            RemoteResult.RETRY, RemoteResult.DEFERRED -> false
            RemoteResult.DENIED, RemoteResult.CONFLICT -> true
        }
    }

    private suspend fun sync(uid: String, listing: LibraryListing): Boolean {
        val known = base.all(uid)
        for (book in listing.books) {
            if (!handle(book, known[book.documentId])) return false
        }
        // An empty or partly read folder never deletes anything (it may just be new, or unreadable right now).
        if (listing.complete && listing.books.isNotEmpty()) dropDeleted(known.keys, listing.books)
        return true
    }

    private suspend fun handle(book: CloudBook, baseSha: String?): Boolean {
        val row = local.row(book.documentId)
        return when {
            row == null -> local.deleting(book.documentId) || addNew(book)
            row.deletedAt != null || row.type != book.type -> true
            else -> compare(row, book, baseSha)
        }
    }

    private suspend fun addNew(book: CloudBook): Boolean {
        if (local.hasContent(book.sha256)) return true // the same file is here already, under another id
        val result = local.addNew(book, book.documentId, book.title) { cloud.download(book, it) }
        if (result is FileSyncResult.Done) {
            base.set(book.documentId, book.sha256)
            pullMarks(book.documentId, book.documentId)
        }
        return carryOn(result)
    }

    private suspend fun compare(row: DocumentEntity, book: CloudBook, baseSha: String?): Boolean {
        val mine = row.checksum
        return when {
            mine == book.sha256 -> {
                if (baseSha != mine) base.set(row.documentId, mine)
                true
            }
            baseSha == mine -> fetchNewer(row, book)
            baseSha == book.sha256 -> true // only this device changed it: the send step uploads it
            else -> keepBoth(row, book)
        }
    }

    private suspend fun fetchNewer(row: DocumentEntity, book: CloudBook): Boolean {
        val result = local.replaceContent(row, book) { cloud.download(book, it) }
        if (result is FileSyncResult.Done) {
            base.set(row.documentId, book.sha256)
            pullMarks(row.documentId, row.documentId)
        }
        return carryOn(result)
    }

    /** Both sides changed: the other device's version becomes a new book; this device's version stays and is sent. */
    private suspend fun keepBoth(row: DocumentEntity, book: CloudBook): Boolean {
        val copyId = UUID.randomUUID().toString()
        val title = row.title.take(MAX_TITLE) + COPY_SUFFIX
        val result = local.addNew(book, copyId, title) { cloud.download(book, it) }
        if (result is FileSyncResult.Done) {
            pullMarks(row.documentId, copyId)
            base.set(row.documentId, book.sha256) // the other version is safe here now: this one may replace it
            queue.documentChanged(copyId)
            queue.documentChanged(row.documentId)
        }
        return carryOn(result)
    }

    private suspend fun pullMarks(fromId: String, intoId: String) {
        val json = cloud.getMarks(fromId).json ?: return
        runCatching { local.importMarks(intoId, json, fromId) } // best effort: the book itself is already here
    }

    private suspend fun dropDeleted(known: Set<String>, books: List<CloudBook>) {
        val present = books.map { it.documentId }.toSet()
        for (id in known - present) {
            if (local.waiting(id)) continue
            val row = local.row(id)
            if (row != null && row.deletedAt == null) local.moveToTrash(id)
            base.remove(id)
        }
    }

    private fun carryOn(result: FileSyncResult): Boolean =
        result !is FileSyncResult.Retry && result !is FileSyncResult.NeedsConsent

    private companion object {
        const val MAX_TITLE = 200
    }
}
