package com.paperly.app.feature.reader

private const val CONTEXT_CHARS = 200
private const val PART_MARK = '#'

/** One block's share of a mark's text, with the text around it so the book can find exactly this spot. */
internal data class TextPart(val before: String, val text: String, val after: String)

/**
 * A mark that runs over several blocks (bullets, table cells) is drawn block by block: handed over in one piece,
 * a block lying wholly inside it gets a single long line under the whole block instead of one per text line.
 * Cells of one table row come out of the browser's selection separated by a tab, rows and blocks by a line break:
 * both split. Text without either comes back as one part.
 */
internal fun textParts(before: String, text: String, after: String): List<TextPart> {
    val parts = mutableListOf<TextPart>()
    var from = 0
    text.split('\n', '\t').forEach { line ->
        val piece = line.trim()
        if (piece.isNotEmpty()) {
            val start = text.indexOf(piece, from)
            val end = start + piece.length
            parts += TextPart(
                (before + text.substring(0, start)).takeLast(CONTEXT_CHARS),
                piece,
                (text.substring(end) + after).take(CONTEXT_CHARS),
            )
            from = end
        }
    }
    return parts
}

internal fun partId(markId: String, index: Int): String = "$markId$PART_MARK$index"

internal fun markIdOf(decorationId: String): String = decorationId.substringBeforeLast(PART_MARK)
