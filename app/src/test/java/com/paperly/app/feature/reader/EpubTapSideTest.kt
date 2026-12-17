package com.paperly.app.feature.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class EpubTapSideTest {
    @Test
    fun onlyTheOuterFifthOfEachSideTurnsThePage() {
        assertEquals(-1, tapSide(100f, 1000))
        assertEquals(0, tapSide(300f, 1000))
        assertEquals(0, tapSide(700f, 1000))
        assertEquals(1, tapSide(900f, 1000))
    }
}
