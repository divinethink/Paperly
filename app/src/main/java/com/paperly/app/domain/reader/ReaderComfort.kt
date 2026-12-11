package com.paperly.app.domain.reader

import kotlinx.coroutines.flow.Flow

const val MIN_BRIGHTNESS = 0.05f

/**
 * Reader-wide viewing comfort (PDF and EPUB share it). [brightness] null = follow the system;
 * [blueLight] 0 = off .. 1 = strongest warm tint; [blueLightAuto] limits it to [blueFromHour]..[blueUntilHour]
 * (24-hour clock). [eyeBreak] = a gentle reminder every 20 minutes. [edgeTapTurn]/[volumeKeyTurn] = EPUB page turns.
 * [extraDim] 0 = off .. 1 = darkest black veil over the page (for dimming below the screen's own minimum).
 * [grayscale] = colour-free, e-ink-like page. Global, not per-book.
 * [menuTipSeen]: the one-time EPUB "tap to show the menu" hint was shown (default true = no flash before load).
 */
data class ReaderComfort(
    val brightness: Float? = null,
    val blueLight: Float = 0f,
    val keepAwake: Boolean = false,
    val hideBars: Boolean = false,
    val menuTipSeen: Boolean = true,
    val blueLightAuto: Boolean = false,
    val blueFromHour: Int = DEFAULT_FROM_HOUR,
    val blueUntilHour: Int = DEFAULT_UNTIL_HOUR,
    val eyeBreak: Boolean = false,
    val edgeTapTurn: Boolean = true,
    val volumeKeyTurn: Boolean = true,
    val extraDim: Float = 0f,
    val grayscale: Boolean = false,
) {
    fun clamped(): ReaderComfort = copy(
        brightness = brightness?.coerceIn(MIN_BRIGHTNESS, 1f),
        blueLight = blueLight.coerceIn(0f, 1f),
        extraDim = extraDim.coerceIn(0f, 1f),
        blueFromHour = blueFromHour.coerceIn(0, LAST_HOUR),
        blueUntilHour = blueUntilHour.coerceIn(0, LAST_HOUR),
    )

    /** The tint strength to draw at [hour] (0..23): the set strength, or none outside the evening window. */
    fun blueLightAt(hour: Int): Float = if (!blueLightAuto || inBlueWindow(hour)) blueLight else 0f

    /** From..until, also across midnight (20 -> 6); equal hours = all day. */
    fun inBlueWindow(hour: Int): Boolean = when {
        blueFromHour == blueUntilHour -> true
        blueFromHour < blueUntilHour -> hour in blueFromHour until blueUntilHour
        else -> hour >= blueFromHour || hour < blueUntilHour
    }

    fun stepFrom(up: Boolean) = copy(blueFromHour = wrapHour(blueFromHour, up))

    fun stepUntil(up: Boolean) = copy(blueUntilHour = wrapHour(blueUntilHour, up))

    companion object {
        const val DEFAULT_FROM_HOUR = 20
        const val DEFAULT_UNTIL_HOUR = 6
        private const val LAST_HOUR = 23
        private const val HOURS = 24

        private fun wrapHour(hour: Int, up: Boolean): Int = (hour + (if (up) 1 else -1) + HOURS) % HOURS
    }
}

interface ReaderComfortStore {
    val comfort: Flow<ReaderComfort>

    suspend fun save(comfort: ReaderComfort)
}
