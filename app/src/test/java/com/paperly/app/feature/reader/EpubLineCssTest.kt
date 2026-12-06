package com.paperly.app.feature.reader

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EpubLineCssTest {
    private val tint = 0x73F2493C

    @Test
    fun highlightOnALightPageMultipliesWithTheText() {
        val css = epubLineCss(EpubLineStyle(EpubLineKind.HIGHLIGHT, tint, 0f))
        assertTrue(css.contains("mix-blend-mode: multiply"))
    }

    @Test
    fun highlightOnADarkPageIsPlain() {
        val css = epubLineCss(EpubLineStyle(EpubLineKind.HIGHLIGHT_PLAIN, tint, 0f))
        assertFalse(css.contains("mix-blend-mode"))
        assertTrue(css.contains("background-color"))
    }
}
