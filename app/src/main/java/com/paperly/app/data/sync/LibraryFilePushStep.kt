package com.paperly.app.data.sync

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.paperly.app.core.database.DocumentDao
import com.paperly.app.core.database.SyncItemEntity
import com.paperly.app.core.file.DocumentFileStore
import com.paperly.app.core.model.DocumentType
import com.paperly.app.core.model.SyncOperation
import com.paperly.app.domain.sync.LibraryCloudFiles
import com.paperly.app.domain.sync.RemoteResult
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/**
 * Keeps a book's file in the cloud like the Library copy (highlights are already written into the file). Switched
 * off = nothing leaves the phone and the item is simply done. Reads the row and the file at send time (the queue
 * item only says "changed"). A missing row or file is done too: there is nothing to retry.
 */
@Singleton
class LibraryFilePushStep @Inject constructor(
    private val documents: DocumentDao,
    private val files: DocumentFileStore,
    private val cloud: LibraryCloudFiles,
    private val settings: DataStore<Preferences>,
    private val base: LibraryBase,
    private val local: LibraryLocalBooks,
) {
    suspend fun sync(item: SyncItemEntity): RemoteResult = when {
        settings.data.first()[SyncPrefs.LIBRARY_FILES] != true -> RemoteResult.OK
        item.operation == SyncOperation.DELETE -> delete(item.entityId)
        else -> put(item.entityId)
    }

    private suspend fun delete(id: String): RemoteResult {
        val result = cloud.delete(id)
        if (result == RemoteResult.OK) base.remove(id)
        return result
    }

    private suspend fun put(documentId: String): RemoteResult {
        val document = documents.getById(documentId)
        val file = files.resolve(documentId)
        val syncable = document != null && file != null &&
            (document.type == DocumentType.PDF || document.type == DocumentType.EPUB)
        if (!syncable) return RemoteResult.OK
        val sent = cloud.put(documentId, file, document.checksum, document.title)
        if (sent != RemoteResult.OK) return sent
        base.set(documentId, document.checksum)
        // The marks list goes after the book; if it fails the whole item is tried again (the book is a no-op then).
        return local.marksJson(documentId)?.let { cloud.putMarks(documentId, it) } ?: RemoteResult.OK
    }
}

/** The per-kind senders of the sync queue, kept together so the processor's constructor stays small. */
@Singleton
class SyncItemSteps @Inject constructor(
    val reading: ReadingPushStep,
    val files: LibraryFilePushStep,
    val pull: LibraryFilePullStep,
)
