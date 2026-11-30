package com.paperly.app.core.file

import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The older files of "Continue from device": when a new file replaces the current one, the current one is kept
 * here (newest first, limits in [trimHistory]). Opening one makes it the current file again (see
 * [DeviceRecentStore.promote]). [root] is the device-recent folder; [slots] are its current files.
 */
class DeviceRecentHistory internal constructor(
    root: File,
    private val slots: Map<RecentKind, StateFlow<DeviceRecent?>>,
) {
    private val dir = File(root, HISTORY_DIR)
    private val state = RecentKind.entries.associateWith { MutableStateFlow(listHistory(dir, it)) }

    fun observe(kind: RecentKind): StateFlow<List<DeviceRecent>> = state.getValue(kind)

    /** Removes one older file from the list and the phone (the user's "remove", or it became the current file). */
    fun forget(kind: RecentKind, checksum: String) {
        removeHistoryEntry(dir, kind, checksum)
        refresh()
    }

    /** Keeps [entry] before it is replaced. False when it could not be kept (the caller must then not replace it). */
    internal fun keep(entry: DeviceRecent): Boolean = archiveEntry(dir, entry).also { refresh() }

    internal fun take(kind: RecentKind, checksum: String): DeviceRecent? = readHistoryEntry(dir, kind, checksum)

    private fun refresh() {
        val current = slots.values.mapNotNull { it.value }
        trimHistory(dir, current.map { it.kind }.toSet(), current.sumOf { it.file.length() })
        state.forEach { (kind, flow) -> flow.value = listHistory(dir, kind) }
    }
}
