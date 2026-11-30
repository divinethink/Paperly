package com.paperly.app.feature.reader

import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange

/** Rest time before select / quick box starts; longer than the system long-press, so reading touches pass. */
internal const val HOLD_PRESS_MS = 700L

/**
 * Waits for [down] to be held still for [HOLD_PRESS_MS]. Returns [down] when it was, and null when the finger
 * moved, lifted, was consumed, or a second finger arrived (page scroll / pinch stay untouched).
 *
 * Uses the scope's own `withTimeoutOrNull`: its `withTimeout` throws a pointer-specific cancellation that a plain
 * `TimeoutCancellationException` catch misses, which would end the whole gesture handler.
 */
internal suspend fun AwaitPointerEventScope.awaitHoldPress(down: PointerInputChange): PointerInputChange? {
    val broken = withTimeoutOrNull(HOLD_PRESS_MS) { waitUntilBroken(down) }
    return down.takeIf { broken == null }
}

private suspend fun AwaitPointerEventScope.waitUntilBroken(down: PointerInputChange) {
    val slop = viewConfiguration.touchSlop
    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { it.id == down.id }
        val gone = change == null || change.isConsumed || !change.pressed
        val moved = change != null && (change.position - down.position).getDistance() > slop
        if (gone || moved || event.changes.size > 1) return
    }
}
