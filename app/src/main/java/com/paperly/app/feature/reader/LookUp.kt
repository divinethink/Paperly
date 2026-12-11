package com.paperly.app.feature.reader

import android.app.Activity
import android.content.Context
import android.content.Intent
import com.paperly.app.R

internal const val LOOKUP_MAX_CHARS = 500

/** The selection as handed to a dictionary or translate app: trimmed and capped; null = nothing to look up. */
internal fun lookUpText(selected: String?): String? =
    selected?.trim()?.takeIf { it.isNotEmpty() }?.take(LOOKUP_MAX_CHARS)

/**
 * Hands the selected text to whichever installed app offers to process text (Google Translate, a dictionary...).
 * Only the picked text leaves, and only to the app the person chooses; Paperly sends nothing itself.
 */
internal fun lookUp(context: Context, selected: String?) {
    val text = lookUpText(selected) ?: return
    val send = Intent(Intent.ACTION_PROCESS_TEXT)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_PROCESS_TEXT, text)
        .putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
    val chooser = Intent.createChooser(send, context.getString(R.string.reader_select_lookup))
    if (context !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(chooser) }
}
