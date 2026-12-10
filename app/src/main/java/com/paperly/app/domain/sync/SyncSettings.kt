package com.paperly.app.domain.sync

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** User policy for sync. Defaults are the safe ones: Wi-Fi only, not paused. */
interface SyncSettings {
    val wifiOnly: Flow<Boolean>

    /** Paused = nothing is sent or received; the queue is kept and continues on resume. */
    val paused: Flow<Boolean>

    /** Off by default. On = every PDF/EPUB of the Library is kept in the user's Drive and follows deletes. */
    val libraryFiles: Flow<Boolean> get() = flowOf(false)

    suspend fun setLibraryFiles(value: Boolean) {
        // nothing to do by default (test fakes)
    }

    suspend fun setWifiOnly(value: Boolean)

    suspend fun setPaused(value: Boolean)
}
