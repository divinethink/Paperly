package com.paperly.app.domain.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReaderComfortTest {
    @Test
    fun defaultsFollowSystemAndAreOff() {
        val c = ReaderComfort()
        assertNull(c.brightness)
        assertEquals(0f, c.blueLight, 0f)
        assertEquals(false, c.keepAwake)
        assertEquals(false, c.hideBars)
    }

    @Test
    fun clampedKeepsValuesInRange() {
        val c = ReaderComfort(brightness = 5f, blueLight = -1f).clamped()
        assertEquals(1f, c.brightness!!, 0f)
        assertEquals(0f, c.blueLight, 0f)
    }

    @Test
    fun brightnessNeverGoesBlack() {
        assertEquals(MIN_BRIGHTNESS, ReaderComfort(brightness = 0f).clamped().brightness!!, 0f)
    }

    @Test
    fun systemBrightnessStaysNullAfterClamp() {
        assertNull(ReaderComfort(brightness = null).clamped().brightness)
    }

    @Test
    fun newSettingsDefaultToSafeValues() {
        val c = ReaderComfort()
        assertEquals(false, c.blueLightAuto)
        assertEquals(false, c.eyeBreak)
        assertEquals(true, c.edgeTapTurn)
        assertEquals(true, c.volumeKeyTurn)
    }

    @Test
    fun extraDimAndGrayscaleDefaultOffAndStayInRange() {
        val c = ReaderComfort()
        assertEquals(0f, c.extraDim, 0f)
        assertEquals(false, c.grayscale)
        assertEquals(1f, ReaderComfort(extraDim = 3f).clamped().extraDim, 0f)
        assertEquals(0f, ReaderComfort(extraDim = -1f).clamped().extraDim, 0f)
    }

    @Test
    fun scheduleOffAlwaysShowsTheTint() {
        val c = ReaderComfort(blueLight = 0.4f)
        assertEquals(0.4f, c.blueLightAt(12), 0f)
    }

    @Test
    fun scheduleCrossesMidnight() {
        val c = ReaderComfort(blueLight = 0.4f, blueLightAuto = true, blueFromHour = 20, blueUntilHour = 6)
        assertEquals(0.4f, c.blueLightAt(22), 0f)
        assertEquals(0.4f, c.blueLightAt(3), 0f)
        assertEquals(0f, c.blueLightAt(6), 0f)
        assertEquals(0f, c.blueLightAt(14), 0f)
        assertEquals(0.4f, c.blueLightAt(20), 0f)
    }

    @Test
    fun scheduleInsideOneDayAndEqualHours() {
        val day = ReaderComfort(blueLight = 0.5f, blueLightAuto = true, blueFromHour = 8, blueUntilHour = 18)
        assertEquals(0.5f, day.blueLightAt(9), 0f)
        assertEquals(0f, day.blueLightAt(18), 0f)
        assertEquals(0.5f, day.copy(blueUntilHour = 8).blueLightAt(15), 0f)
    }

    @Test
    fun hoursWrapAroundAndStayInRange() {
        assertEquals(0, ReaderComfort(blueFromHour = 23).stepFrom(true).blueFromHour)
        assertEquals(23, ReaderComfort(blueUntilHour = 0).stepUntil(false).blueUntilHour)
        assertEquals(23, ReaderComfort(blueFromHour = 99).clamped().blueFromHour)
    }
}
