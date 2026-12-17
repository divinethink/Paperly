package com.paperly.app.domain.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class EpubTypographyTest {
    @Test
    fun paragraphSettingsStartOffAndStayInRange() {
        val t = EpubTypography()
        assertEquals(0f, t.paragraphSpacing, 0f)
        assertEquals(0f, t.paragraphIndent, 0f)
        assertFalse(t.hyphenate)
        assertEquals(0f, t.stepSpacing(false).paragraphSpacing, 0f)
        assertEquals(0f, t.stepIndent(false).paragraphIndent, 0f)
        assertEquals(EpubTypography.MAX_SPACING, EpubTypography(paragraphSpacing = 9f).coerced().paragraphSpacing, 0f)
        assertEquals(EpubTypography.MAX_INDENT, EpubTypography(paragraphIndent = 9f).coerced().paragraphIndent, 0f)
    }

    @Test
    fun stepsDoNotDrift() {
        var t = EpubTypography()
        repeat(3) { t = t.stepSpacing(true) }
        assertEquals(0.75f, t.paragraphSpacing, 0f)
        repeat(2) { t = t.stepIndent(true) }
        assertEquals(1f, t.paragraphIndent, 0f)
    }
}
