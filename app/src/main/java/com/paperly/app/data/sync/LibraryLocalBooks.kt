package com.paperly.app.data.sync

import com.paperly.app.core.database.CloudSyncDao
import com.paperly.app.core.database.DocumentDao
import com.paperly.app.core.database.DocumentEntity
import com.paperly.app.core.database.SyncItemDao
import com.paperly.app.core.database.TrashDao
import com.paperly.app.core.file.DocumentFileStore
import com.paperly.app.data.backup.BackupExtrasStore
import com.paperly.app.domain.sync.CloudBook
import com.paperly.app.domain.sync.DownloadTarget
import com.paperly.app.domain.sync.FileSyncResult
import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val BUFFER = 64 * 1024

private fun newId(): String = UUID.randomUUID().toString()

/**
 * The phone's side of book sync: adds a downloaded book to the Library (same document id as on the other device),
 * swaps in a newer verified file, and moves a book the other device deleted to Trash. Nothing becomes visible
 * before its checksum matched, and nothing is ever hard-deleted here.
 */
@Singleton
class LibraryLocalBooks @Inject constructor(
    private val documents: DocumentDao,
    private val trash: TrashDao,
    private val cloudSync: CloudSyncDao,
    private val syncDao: SyncItemDao,
    private val files: DocumentFileStore,
    private val extras: BackupExtrasStore,
) {
    suspend fun row(id: String): DocumentEntity? = documents.getById(id)

    /** A delete of this book is still queued: it must not come back from the cloud. */
    suspend fun deleting(id: String): Boolean = syncDao.countFileDeletes(id) > 0

    /** A send or delete for this book is still queued: this device's state is newer than the cloud's. */
    suspend fun waiting(id: String): Boolean = syncDao.countFileItems(id) > 0

    /** The same file content is already in the Library (under whatever id). */
    suspend fun hasContent(sha256: String): Boolean = documents.findActiveByChecksum(sha256) != null

    /** Downloads [book] and adds it as a new Library book [id]. Anything but Done leaves no trace. */
    suspend fun addNew(
        book: CloudBook,
        id: String,
        title: String,
        download: suspend (DownloadTarget) -> FileSyncResult,
    ): FileSyncResult {
        val target = StoreTarget(files, id)
        val result = download(target)
        val path = target.path
        if (result !is FileSyncResult.Done) return result
        if (path == null) return FileSyncResult.Retry
        val now = System.currentTimeMillis()
        val entity = DocumentEntity(
            documentId = id,
            title = title,
            type = book.type,
            sizeBytes = target.size,
            checksum = book.sha256,
            localUri = path,
            createdAt = now,
            updatedAt = now,
        )
        val inserted = try {
            documents.insert(entity) != -1L
        } catch (e: CancellationException) {
            files.delete(id)
            throw e
        } catch (e: Exception) {
            false
        }
        if (!inserted) files.delete(id) // no orphan file when the row was not written
        return if (inserted) result else FileSyncResult.Retry
    }

    /** Replaces the file of [row] by the verified download of [book] (atomic; the old file stays until then). */
    suspend fun replaceContent(
        row: DocumentEntity,
        book: CloudBook,
        download: suspend (DownloadTarget) -> FileSyncResult,
    ): FileSyncResult {
        val file = files.resolve(row.documentId) ?: return FileSyncResult.Denied
        val target = TempTarget(File(file.parentFile, "${file.name}.sync.tmp"))
        val result = download(target)
        if (result !is FileSyncResult.Done) {
            target.discard()
            return result
        }
        withContext(Dispatchers.IO) {
            Files.move(target.file.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE)
        }
        val now = System.currentTimeMillis()
        cloudSync.replaceFile(row.documentId, book.sha256, file.length(), now, row.storageState)
        return result
    }

    /** The other device deleted the book: it goes to Trash here (still restorable). */
    suspend fun moveToTrash(id: String) {
        trash.softDelete(id, System.currentTimeMillis())
    }

    suspend fun marksJson(id: String): String? =
        extras.collect(setOf(id)).takeUnless { LibraryMarks.isEmpty(it) }?.let { LibraryMarks.encode(it) }

    /**
     * Adds the marks in [json] (which belong to [fromId]) to book [id]; existing marks are never overwritten. For a
     * different book (a conflict copy) every mark gets a new id, because ids are unique across books.
     */
    suspend fun importMarks(id: String, json: String, fromId: String = id) {
        val found = LibraryMarks.decode(json, fromId)
        val moved = if (id == fromId) {
            found
        } else {
            found.copy(
                annotations = found.annotations.map { it.copy(annotationId = newId(), documentId = id) },
                bookmarks = found.bookmarks.map { it.copy(bookmarkId = newId(), documentId = id) },
            )
        }
        extras.restore(id, moved)
    }

    private class StoreTarget(private val files: DocumentFileStore, private val id: String) : DownloadTarget {
        var path: String? = null
        var size: Long = 0

        override suspend fun store(input: InputStream): String {
            val stored = files.storeFrom(input, id)
            path = stored.path
            size = stored.sizeBytes
            return stored.checksum
        }

        override suspend fun discard() {
            files.delete(id)
            path = null
        }
    }

    private class TempTarget(val file: File) : DownloadTarget {
        override suspend fun store(input: InputStream): String = withContext(Dispatchers.IO) {
            val digest = MessageDigest.getInstance("SHA-256")
            file.outputStream().use { out ->
                val buffer = ByteArray(BUFFER)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    digest.update(buffer, 0, n)
                    out.write(buffer, 0, n)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }

        override suspend fun discard() {
            withContext(Dispatchers.IO) { file.delete() }
        }
    }
}
