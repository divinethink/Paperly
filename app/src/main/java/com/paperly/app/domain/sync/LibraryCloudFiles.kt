package com.paperly.app.domain.sync

import java.io.File

/** A book as the cloud lists it. [sha256] = lowercase hex of the file; [fileId] is only meaningful to the store. */
class CloudBook(
    val documentId: String,
    val title: String,
    val type: String,
    val sizeBytes: Long,
    val sha256: String,
    val fileId: String,
)

/**
 * The cloud's books. [complete] = the whole folder was read; only then may a book missing from [books] be taken as
 * deleted. A folder that does not exist (yet) is OK with no books and not complete.
 */
class LibraryListing(
    val result: RemoteResult,
    val books: List<CloudBook> = emptyList(),
    val complete: Boolean = false,
)

/** The marks list of a book as JSON text; [json] is null when there is none or [result] is not OK. */
class CloudMarks(val result: RemoteResult, val json: String? = null)

/** The Library's books in the cloud (one file per document, highlights already written into the file). */
interface LibraryCloudFiles {
    /**
     * Makes the cloud copy of [documentId] equal to [file] ([sha256] = lowercase hex of its content). An identical
     * copy already there is left alone; a new copy is checked before any older copy is removed.
     */
    suspend fun put(documentId: String, file: File, sha256: String, title: String): RemoteResult

    /** Removes every cloud copy of [documentId] (book and marks list). No copy at all counts as done (OK). */
    suspend fun delete(documentId: String): RemoteResult

    /** Every book in the cloud. */
    suspend fun list(): LibraryListing

    /** Downloads [book] into [target]; a checksum mismatch discards it and returns Retry. */
    suspend fun download(book: CloudBook, target: DownloadTarget): FileSyncResult

    /** Stores the marks list ([json]) of [documentId], replacing the older one. */
    suspend fun putMarks(documentId: String, json: String): RemoteResult

    /** The marks list of [documentId], if there is one. */
    suspend fun getMarks(documentId: String): CloudMarks
}
