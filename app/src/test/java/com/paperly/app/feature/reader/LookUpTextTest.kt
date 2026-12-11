package com.paperly.app.feature.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LookUpTextTest {
    @Test
    fun nothingToLookUpWhenEmptyOrBlank() {
        assertNull(lookUpText(null))
        assertNull(lookUpText(""))
        assertNull(lookUpText("  \n "))
    }

    @Test
    fun surroundingSpaceIsTrimmed() {
        assertEquals("শব্দ", lookUpText("  শব্দ \n"))
    }

    @Test
    fun longTextIsCapped() {
        assertEquals(LOOKUP_MAX_CHARS, lookUpText("a".repeat(LOOKUP_MAX_CHARS + 50))!!.length)
    }
}
