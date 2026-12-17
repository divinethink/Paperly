package com.paperly.app.domain.reader

import kotlin.math.roundToInt
import kotlinx.coroutines.flow.Flow

/**
 * Reading fonts. Stored by [key]; unknown/missing values fall back to [SERIF]. [assetFile] = bundled TTF under
 * `assets/fonts/` (null = system generic); [family] = the CSS family name registered with Readium (no spaces).
 */
enum class EpubFont(val key: String, val family: String, val assetFile: String? = null) {
    SERIF("serif", "serif"),
    SANS("sans", "sans-serif"),
    HIND_SILIGURI("hind_siliguri", "HindSiliguri", "HindSiliguri-Regular.ttf"),
    NOTO_SERIF_BENGALI("noto_serif_bengali", "NotoSerifBengali", "NotoSerifBengali-Regular.ttf"),
    INTER("inter", "Inter", "Inter-Regular.ttf"),
    ;

    companion object {
        fun fromKey(key: String?): EpubFont = entries.firstOrNull { it.key == key } ?: SERIF
    }
}

/** Global EPUB typography (multipliers, like Readium). Steps clamp, so stored junk never breaks rendering. */
data class EpubTypography(
    val font: EpubFont = EpubFont.SERIF,
    val fontScale: Float = DEFAULT_SCALE,
    val lineSpacing: Float = DEFAULT_LINE,
    val margin: Float = DEFAULT_MARGIN,
    val scroll: Boolean = false,
    val justify: Boolean = false,
    val hyphenate: Boolean = false,
    val paragraphSpacing: Float = 0f,
    val paragraphIndent: Float = 0f,
) {
    fun coerced() = copy(
        fontScale = fontScale.coerceIn(MIN_SCALE, MAX_SCALE),
        lineSpacing = lineSpacing.coerceIn(MIN_LINE, MAX_LINE),
        margin = margin.coerceIn(MIN_MARGIN, MAX_MARGIN),
        paragraphSpacing = paragraphSpacing.coerceIn(0f, MAX_SPACING),
        paragraphIndent = paragraphIndent.coerceIn(0f, MAX_INDENT),
    )

    /** The "Book look" preset: pages like a printed book. Text size stays as the reader set it. */
    fun bookLook() = copy(
        font = EpubFont.NOTO_SERIF_BENGALI,
        lineSpacing = DEFAULT_LINE,
        margin = BOOK_MARGIN,
        scroll = false,
        justify = true,
        hyphenate = false,
        paragraphSpacing = 0f,
        paragraphIndent = BOOK_INDENT,
    )

    fun stepScale(up: Boolean) = copy(fontScale = step(fontScale, SCALE_STEP, up)).coerced()
    fun stepLine(up: Boolean) = copy(lineSpacing = step(lineSpacing, LINE_STEP, up)).coerced()
    fun stepMargin(up: Boolean) = copy(margin = step(margin, MARGIN_STEP, up)).coerced()
    fun stepSpacing(up: Boolean) = copy(paragraphSpacing = step(paragraphSpacing, SPACING_STEP, up)).coerced()
    fun stepIndent(up: Boolean) = copy(paragraphIndent = step(paragraphIndent, INDENT_STEP, up)).coerced()

    companion object {
        const val DEFAULT_SCALE = 1f
        const val DEFAULT_LINE = 1.4f
        const val DEFAULT_MARGIN = 1f
        const val MIN_SCALE = 0.7f
        const val MAX_SCALE = 2.5f
        const val MIN_LINE = 1f
        const val MAX_LINE = 2.2f
        const val MIN_MARGIN = 0.5f
        const val MAX_MARGIN = 2.5f
        const val MAX_SPACING = 2f // paragraph gap, in multiples of the font size; 0 = the book's own look
        const val MAX_INDENT = 3f // first-line indent, in multiples of the font size; 0 = none
        private const val BOOK_MARGIN = 1.25f
        private const val BOOK_INDENT = 1.5f
        private const val SPACING_STEP = 0.25f
        private const val INDENT_STEP = 0.5f
        private const val SCALE_STEP = 0.1f
        private const val LINE_STEP = 0.1f
        private const val MARGIN_STEP = 0.25f
        private const val ROUND = 100f

        // Rounded to 2 decimals so repeated steps never drift (0.1f + 0.1f ...).
        private fun step(value: Float, delta: Float, up: Boolean): Float =
            ((value + if (up) delta else -delta) * ROUND).roundToInt() / ROUND
    }
}

interface EpubTypographyStore {
    val typography: Flow<EpubTypography>

    suspend fun save(typography: EpubTypography)
}
