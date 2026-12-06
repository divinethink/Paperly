package com.paperly.app.feature.reader

import com.paperly.app.domain.reader.AnnotationType
import com.paperly.app.domain.reader.HighlightStrength
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkRulesTest {
    @Test
    fun boxIsOnlyForScans() {
        assertTrue(boxAllowed(isScan = true, probed = false, readableText = false))
        assertTrue(boxAllowed(isScan = false, probed = true, readableText = false))
        assertFalse(boxAllowed(isScan = false, probed = true, readableText = true))
        assertFalse(boxAllowed(isScan = false, probed = false, readableText = false))
        assertFalse(AnnotationType.BOX in pdfMarkTypes(false))
        assertTrue(AnnotationType.BOX in pdfMarkTypes(true))
    }

    @Test
    fun aMarkOverSeveralBlocksIsSplitWithItsContext() {
        val parts = textParts("a ", "one\n  two\n\nthree", " z")
        assertEquals(listOf("one", "two", "three"), parts.map { it.text })
        assertEquals("a one\n  ", parts[1].before)
        assertEquals("\n\nthree z", parts[1].after)
    }

    @Test
    fun tableCellsOfOneRowAreSplitByTheTab() {
        val parts = textParts("", "one two\tthree\tfour\nfive", "")
        assertEquals(listOf("one two", "three", "four", "five"), parts.map { it.text })
    }

    @Test
    fun theLevelChipStepsRoundAndWraps() {
        val all = listOf("a", "b", "c")
        assertEquals("b", nextOf("a", all))
        assertEquals("a", nextOf("c", all))
    }

    @Test
    fun textInOneBlockStaysWhole() {
        assertEquals(1, textParts("", "just one line", "").size)
        assertEquals("id", markIdOf(partId("id", 2)))
        assertEquals("id", markIdOf("id"))
    }

    @Test
    fun anUnknownStrengthReadsAsMedium() {
        assertEquals(HighlightStrength.MEDIUM, HighlightStrength.fromKey(null))
        assertEquals(HighlightStrength.STRONG, HighlightStrength.fromKey("strong"))
    }
}
