package com.paperly.app.feature.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EpubPageNumberTest {
    @Test
    fun showsPositionOfTotal() {
        assertEquals("14 / 220", pageNumber(14, 220, 0.06))
    }

    @Test
    fun theEndOfTheBookIsTheLastPage() {
        assertEquals("220 / 220", pageNumber(218, 220, 1.0))
    }

    @Test
    fun nothingIsShownWithoutACount() {
        assertNull(pageNumber(null, 220, 0.5))
        assertNull(pageNumber(3, 0, 0.5))
    }
}
