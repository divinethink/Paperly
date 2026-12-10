package com.paperly.app.data.phone

import com.paperly.app.core.file.RecentKind

/** Most files listed from one folder (newest first); the rest are cut so a huge folder stays quick. */
const val MAX_PHONE_FILES = 500

/** Most folders kept in "Open from phone". */
const val MAX_PHONE_FOLDERS = 8

private const val FOLDER_SEPARATOR = '\n'

/** One PDF/EPUB found in a folder: [uri] is a document URI inside the chosen tree. */
data class PhoneFile(val uri: String, val name: String, val mime: String?, val modified: Long, val size: Long)

/** A sub-folder inside the chosen folder: [docId] is its document id in the tree. */
data class PhoneDir(val docId: String, val name: String)

/** A folder chosen once through the system picker; [label] is a short readable path. */
data class PhoneFolder(val uri: String, val label: String)

/** What a folder holds right now: the files, or "not available" (removed, permission taken away, unreadable). */
sealed interface PhoneListing {
    data class Ready(val files: List<PhoneFile>, val dirs: List<PhoneDir> = emptyList()) : PhoneListing
    data object Unavailable : PhoneListing
}

/** true = a file of this [name]/[mime] is a [kind] (by extension first, then by type). */
fun isPhoneKind(name: String?, mime: String?, kind: RecentKind): Boolean =
    name?.endsWith("." + kind.ext, ignoreCase = true) == true || mime == mimeOf(kind)

private fun mimeOf(kind: RecentKind): String = when (kind) {
    RecentKind.PDF -> "application/pdf"
    RecentKind.EPUB -> "application/epub+zip"
}

/** Keeps the files of [kind], newest first (same time: by name), at most [MAX_PHONE_FILES]. */
fun selectPhoneFiles(rows: List<PhoneFile>, kind: RecentKind): List<PhoneFile> =
    rows.filter { isPhoneKind(it.name, it.mime, kind) }
        .sortedWith(compareByDescending<PhoneFile> { it.modified }.thenBy { it.name.lowercase() })
        .take(MAX_PHONE_FILES)

/** The folder URIs as one preference value (a URI never holds a line break). */
internal fun encodeFolders(uris: List<String>): String = uris.joinToString(FOLDER_SEPARATOR.toString())

internal fun decodeFolders(raw: String?): List<String> =
    raw.orEmpty().split(FOLDER_SEPARATOR).map { it.trim() }.filter { it.isNotEmpty() }.distinct()

/** [uri] added at the end; already there = unchanged; null when the list is full. */
internal fun withFolder(current: List<String>, uri: String, max: Int = MAX_PHONE_FOLDERS): List<String>? = when {
    uri in current -> current
    current.size >= max -> null
    else -> current + uri
}
