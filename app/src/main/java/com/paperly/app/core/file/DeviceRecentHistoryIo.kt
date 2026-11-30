package com.paperly.app.core.file

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import org.json.JSONObject

/** Folder (inside the device-recent folder) that holds the older files of "Continue from device". */
internal const val HISTORY_DIR = "history"

/** At most this many files per kind are kept, the current one included. */
internal const val MAX_RECENT_PER_KIND = 10

/** All kept files together stay under this size; the oldest older files go first. */
internal const val MAX_RECENT_BYTES = 300L * 1024 * 1024

private val SAFE_CHECKSUM = Regex("[0-9a-f]{1,128}")

internal fun historyFile(dir: File, kind: RecentKind, checksum: String): File =
    File(dir, "${kind.key}-$checksum.${kind.ext}")

private fun historyMeta(dir: File, kind: RecentKind, checksum: String): File =
    File(dir, "${kind.key}-$checksum.json")

/** One older file, or null when it is gone or unreadable. */
internal fun readHistoryEntry(dir: File, kind: RecentKind, checksum: String): DeviceRecent? = runCatching {
    require(SAFE_CHECKSUM.matches(checksum))
    val meta = JSONObject(historyMeta(dir, kind, checksum).readText())
    DeviceRecent(
        kind = kind,
        title = meta.getString("title"),
        checksum = checksum,
        openedAt = meta.getLong("openedAt"),
        page = meta.optInt("page", -1).takeIf { it >= 0 },
        file = historyFile(dir, kind, checksum),
    ).takeIf { it.file.isFile }
}.getOrNull()

/** The older files of [kind], newest first. */
internal fun listHistory(dir: File, kind: RecentKind): List<DeviceRecent> {
    val prefix = "${kind.key}-"
    return dir.listFiles { f -> f.name.startsWith(prefix) && f.name.endsWith(".json") }
        .orEmpty()
        .mapNotNull { readHistoryEntry(dir, kind, it.name.removePrefix(prefix).removeSuffix(".json")) }
        .sortedByDescending { it.openedAt }
}

/** Copies [entry] into [dir] (skipped when the same bytes are already there), then writes its small description. */
internal fun archiveEntry(dir: File, entry: DeviceRecent): Boolean {
    val part = File(dir, "${entry.kind.key}.part")
    val metaPart = File(dir, "${entry.kind.key}.json.part")
    return runCatching {
        require(SAFE_CHECKSUM.matches(entry.checksum))
        dir.mkdirs()
        val target = historyFile(dir, entry.kind, entry.checksum)
        if (!target.isFile || target.length() != entry.file.length()) {
            entry.file.copyTo(part, overwrite = true)
            check(part.length() == entry.file.length()) { "short copy" }
            Files.move(part.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
        val meta = JSONObject()
            .put("title", entry.title)
            .put("openedAt", entry.openedAt)
            .put("page", entry.page ?: -1)
        metaPart.writeText(meta.toString())
        Files.move(
            metaPart.toPath(),
            historyMeta(dir, entry.kind, entry.checksum).toPath(),
            StandardCopyOption.REPLACE_EXISTING,
        )
    }.onFailure {
        part.delete()
        metaPart.delete()
    }.isSuccess
}

internal fun removeHistoryEntry(dir: File, kind: RecentKind, checksum: String) {
    if (!SAFE_CHECKSUM.matches(checksum)) return
    runCatching { historyFile(dir, kind, checksum).delete() }
    runCatching { historyMeta(dir, kind, checksum).delete() }
}

/**
 * Keeps the older files within the limits: per kind (the current file takes one place, [slotKinds] says which kinds
 * have one) and in total size ([slotBytes] = what the current files already use).
 */
internal fun trimHistory(dir: File, slotKinds: Set<RecentKind>, slotBytes: Long) {
    RecentKind.entries.forEach { kind ->
        val room = MAX_RECENT_PER_KIND - if (kind in slotKinds) 1 else 0
        listHistory(dir, kind).drop(room).forEach { removeHistoryEntry(dir, it.kind, it.checksum) }
    }
    val all = RecentKind.entries.flatMap { listHistory(dir, it) }.sortedBy { it.openedAt }
    var total = slotBytes + all.sumOf { it.file.length() }
    for (entry in all) {
        if (total <= MAX_RECENT_BYTES) break
        total -= entry.file.length()
        removeHistoryEntry(dir, entry.kind, entry.checksum)
    }
}
