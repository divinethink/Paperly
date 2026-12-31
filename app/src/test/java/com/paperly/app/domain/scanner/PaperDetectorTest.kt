package com.paperly.app.domain.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val DARK = -0xdfdfe0
private const val LIGHT = -0x1f1f20
private const val SIDE = 100
private const val DELTA = 0.02f

class PaperDetectorTest {
    private fun picture(columns: IntRange, rows: IntRange) =
        IntArray(SIDE * SIDE) { if (it % SIDE in columns && it / SIDE in rows) LIGHT else DARK }

    @Test
    fun findsThePaperOnADarkBackground() {
        val quad = PaperDetector.detect(picture(10..89, 20..79), SIDE, SIDE)!!
        assertEquals(0.1f, quad.tl.x, DELTA)
        assertEquals(0.2f, quad.tl.y, DELTA)
        assertEquals(0.9f, quad.br.x, DELTA)
        assertEquals(0.8f, quad.br.y, DELTA)
    }

    @Test
    fun staysAwayWhenNotSure() {
        assertNull(PaperDetector.detect(IntArray(SIDE * SIDE) { LIGHT }, SIDE, SIDE))
        assertNull(PaperDetector.detect(picture(10..19, 10..19), SIDE, SIDE))
    }
}
