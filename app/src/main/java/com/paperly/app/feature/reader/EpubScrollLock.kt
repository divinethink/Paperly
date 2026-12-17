package com.paperly.app.feature.reader

import android.view.MotionEvent
import android.view.ViewConfiguration
import kotlin.math.abs

private const val SIDEWAYS_RATIO = 2f // a chapter swipe must be at least twice as wide as it is tall

/** True when a drag of ([dx], [dy]) is up/down (or slanted), so its sideways part must not reach the book. */
internal fun isScrollDrag(dx: Float, dy: Float): Boolean = abs(dx) < abs(dy) * SIDEWAYS_RATIO

/**
 * Scroll mode: Readium changes the chapter on a sideways swipe, so a slanted scroll near the end of a chapter could
 * jump to the next one. Once a gesture starts as a scroll, its x position is held where the finger went down.
 */
internal class ScrollLock(private val slop: Int) {
    private var downX = 0f
    private var downY = 0f
    private var decided = false
    private var locked = false

    fun apply(ev: MotionEvent) {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            downX = ev.x
            downY = ev.y
            decided = false
            locked = false
            return
        }
        if (!decided) decide(ev)
        if (locked) ev.offsetLocation(downX - ev.x, 0f)
    }

    private fun decide(ev: MotionEvent) {
        val dx = ev.x - downX
        val dy = ev.y - downY
        if (abs(dx) <= slop && abs(dy) <= slop) return
        decided = true
        // a drag after a long press is a text selection: leave it alone
        val selecting = ev.eventTime - ev.downTime >= ViewConfiguration.getLongPressTimeout()
        locked = !selecting && isScrollDrag(dx, dy)
    }
}
