package com.paperly.app.data.sync

import com.paperly.app.domain.sync.SyncQueue

/** Remembers which documents were reported as changed (tests only). */
internal class RecordingSyncQueue : SyncQueue {
    val changed = mutableListOf<String>()

    override suspend fun documentChanged(id: String) {
        changed += id
    }

    override suspend fun documentsChanged(ids: List<String>) {
        changed += ids
    }

    override suspend fun readingChanged(id: String) = Unit

    override suspend fun readingFlush(id: String) = Unit

    override suspend fun documentDeleted(id: String) = Unit

    override suspend fun allDocumentsChanged() = Unit

    override suspend fun kick() = Unit

    override suspend fun retryFailed() = Unit

    override suspend fun resumeDeferred() = Unit
}
