package com.paperly.app.feature.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import com.paperly.app.core.ui.theme.readerPalette
import com.paperly.app.domain.reader.EpubFont
import com.paperly.app.domain.reader.EpubTypography
import com.paperly.app.domain.reader.ReaderTheme
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.navigator.preferences.Color as ReadiumColor
import org.readium.r2.navigator.preferences.FontFamily
import org.readium.r2.navigator.preferences.TextAlign
import org.readium.r2.navigator.preferences.Theme
import org.readium.r2.shared.ExperimentalReadiumApi

/** Maps our typography + reader theme to Readium preferences. publisherStyles=false so our values take effect. */
@OptIn(ExperimentalReadiumApi::class)
internal fun EpubTypography.toReadium(theme: ReaderTheme, systemDark: Boolean) = EpubPreferences(
    fontFamily = FontFamily(font.family),
    fontSize = fontScale.toDouble(),
    lineHeight = lineSpacing.toDouble(),
    pageMargins = margin.toDouble(),
    publisherStyles = false,
    // Off by default: a word split with a hyphen can leave the selection handles away from the selected text.
    hyphens = hyphenate,
    // 0 = leave unset, so the book looks exactly as before until the reader asks for a gap or an indent.
    paragraphSpacing = paragraphSpacing.takeIf { it > 0f }?.toDouble(),
    paragraphIndent = paragraphIndent.takeIf { it > 0f }?.toDouble(),
    textColor = epubTextColor(theme, systemDark)?.let { ReadiumColor(it) },
    // Left by default: justify opens big word gaps at larger text sizes, so it is opt-in.
    textAlign = if (justify) TextAlign.JUSTIFY else TextAlign.START,
    scroll = scroll,
    backgroundColor = ReadiumColor(epubPageColor(theme, systemDark)),
    theme = when (theme) {
        ReaderTheme.LIGHT -> Theme.LIGHT
        ReaderTheme.SEPIA, ReaderTheme.WARM -> Theme.SEPIA
        ReaderTheme.DARK, ReaderTheme.AMOLED -> Theme.DARK
        ReaderTheme.AUTO -> if (systemDark) Theme.DARK else Theme.LIGHT
    },
)

/** Softer text on dark pages and brown on sepia/warm (same as the PDF palette); null = Readium's own colour. */
internal fun epubTextColor(theme: ReaderTheme, systemDark: Boolean): Int? = when (theme) {
    ReaderTheme.LIGHT -> null
    ReaderTheme.AUTO -> if (systemDark) readerPalette(theme, true).content.toArgb() else null
    else -> readerPalette(theme, systemDark).content.toArgb()
}

private val LightPage = 0xFFFFFFFF.toInt()
private val SepiaPage = 0xFFFAF4E8.toInt()
private val DarkPage = 0xFF000000.toInt()

/** Page colour, set on the book and on the frame around it so hidden system bars never leave a colour band. */
internal fun epubPageColor(theme: ReaderTheme, systemDark: Boolean): Int = when (theme) {
    ReaderTheme.LIGHT -> LightPage
    ReaderTheme.SEPIA, ReaderTheme.WARM -> SepiaPage
    ReaderTheme.DARK, ReaderTheme.AMOLED -> DarkPage
    ReaderTheme.AUTO -> if (systemDark) DarkPage else LightPage
}

private const val FONT_DIR = "fonts"

/** Serves the bundled fonts to the EPUB web view and declares each family (name = [EpubFont.family]). */
@OptIn(ExperimentalReadiumApi::class)
internal fun EpubNavigatorFragment.Configuration.withBundledFonts(): EpubNavigatorFragment.Configuration = apply {
    servedAssets += "$FONT_DIR/.*"
    EpubFont.entries.forEach { font ->
        val file = font.assetFile ?: return@forEach
        addFontFamilyDeclaration(FontFamily(font.family)) {
            addFontFace { addSource("$FONT_DIR/$file") }
        }
    }
}

/** Compose family for the PDF Reflow view: the bundled TTF, or the system generic for Serif/Sans. */
@Composable
internal fun EpubFont.composeFamily(): androidx.compose.ui.text.font.FontFamily {
    val assets = LocalContext.current.assets
    return remember(this) {
        when {
            assetFile != null ->
                androidx.compose.ui.text.font.FontFamily(Font("$FONT_DIR/$assetFile", assets))
            this == EpubFont.SANS -> androidx.compose.ui.text.font.FontFamily.SansSerif
            else -> androidx.compose.ui.text.font.FontFamily.Serif
        }
    }
}
