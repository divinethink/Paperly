package com.paperly.app.data.sync

import com.paperly.app.data.backup.BackupExtras
import com.paperly.app.data.backup.BackupExtrasCodec
import org.json.JSONException
import org.json.JSONObject

/**
 * The marks list that travels with a book: highlights, notes and bookmarks (reading position has its own sync and
 * scanned-page notes are not part of book sync). Same JSON as a backup, so it is validated by the same reader.
 */
internal object LibraryMarks {
    fun encode(extras: BackupExtras): String {
        val root = JSONObject()
        BackupExtrasCodec.encode(extras.copy(readingState = emptyList(), scanPages = emptyList()), root)
        return root.toString()
    }

    fun isEmpty(extras: BackupExtras): Boolean = extras.annotations.isEmpty() && extras.bookmarks.isEmpty()

    /** Only the marks of [documentId]; anything unreadable gives an empty list, never an exception. */
    fun decode(json: String, documentId: String): BackupExtras = try {
        BackupExtrasCodec.decode(JSONObject(json), setOf(documentId)).first
            .copy(readingState = emptyList(), scanPages = emptyList())
    } catch (e: JSONException) {
        BackupExtras.EMPTY
    }
}
