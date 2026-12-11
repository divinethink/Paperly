package com.paperly.app.feature.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paperly.app.domain.reader.lookFor
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private val MenuGap = 36.dp // the bar sits this far above the selected text (handles hang below it)
private val MenuElevation = 6.dp
private val PanelShape = RoundedCornerShape(16.dp)
private const val POLL_MS = 150L
private const val HALF = 0.5f
private const val SETTLE_POLLS = 4 // the bar shows once the selection has not moved for this many polls
private const val SPOT_TOL_PX = 2f
private val SafeTop = 104.dp // the top bar (and the Annotate strip) may be showing over the book: popups stay below it
private val SafeBottom = 64.dp
private val SafeSide = 12.dp

/** How close a popup may get to the edges of the book view, in px (the bars can lie over the book's top and bottom). */
internal data class EpubSafeArea(val top: Int = 0, val bottom: Int = 0, val side: Int = 0)

@Composable
internal fun rememberSafeArea(): EpubSafeArea {
    val density = LocalDensity.current
    return remember(density) {
        with(density) { EpubSafeArea(SafeTop.roundToPx(), SafeBottom.roundToPx(), SafeSide.roundToPx()) }
    }
}

/** Where a selection or a tapped mark sits, in the pixels of the navigator view. */
data class EpubAnchor(val left: Float, val top: Float, val right: Float, val bottom: Float)

/** Is text selected in the book right now? Fed by [EpubSelectionMenu]. */
internal class EpubSelectionTracker {
    private val _active = MutableStateFlow(false)
    val active: StateFlow<Boolean> = _active.asStateFlow()

    fun set(on: Boolean) {
        _active.value = on
    }
}

private class EpubPicked(val locatorJson: String, val text: String, val anchor: EpubAnchor?)

/**
 * Floating bar above the selected text (below it when there is no room): the same bar as the PDF reader's
 * ([SelectionToolbar]), with the colour/thickness panel opening on the far side of the bar. A mark is saved at once
 * with the shown colour. Must sit in the same box as the navigator, so its pixels line up.
 */
@Composable
internal fun EpubSelectionPopup(tracker: EpubSelectionTracker, annotations: EpubAnnotationController) {
    val active by tracker.active.collectAsStateWithLifecycle()
    val current by annotations.style.collectAsStateWithLifecycle()
    val tools by annotations.tools.collectAsStateWithLifecycle()
    val activity = LocalContext.current as FragmentActivity
    val scope = rememberCoroutineScope()
    var picked by remember { mutableStateOf<EpubPicked?>(null) }
    var settled by remember { mutableStateOf(false) }
    // the finger may still drag the handles: keep reading where the selection is, but show the bar only once it
    // has stopped moving (a bar chasing the handle, flipping above/below, is the "shake")
    LaunchedEffect(active) {
        picked = null
        settled = false
        if (!active) return@LaunchedEffect
        var still = 0
        while (true) {
            val now = readSelection(activity)
            if (now != null) {
                still = if (sameSpot(picked?.anchor, now.anchor)) still + 1 else 0
                picked = now
            }
            settled = still >= SETTLE_POLLS
            delay(POLL_MS)
        }
    }
    val sel = picked?.takeIf { settled } ?: return
    fun finish(action: () -> Unit) {
        action()
        picked = null
        scope.launch { EpubFragmentHost.navigator(activity)?.clearSelection() }
    }
    val gap = with(LocalDensity.current) { MenuGap.toPx() }
    val safe = rememberSafeArea()
    val actions = SelectionActions(
        onColor = { type, color -> annotations.setStyle(tools.lookFor(type).copy(color = color)) },
        onStroke = { type, stroke -> annotations.setStyle(tools.lookFor(type).copy(stroke = stroke)) },
        onMark = { type -> finish { annotations.markSelection(sel.locatorJson, type) } },
        onCopy = { finish { copyText(activity, sel.text) } },
    ).apply { onLookUp = { finish { lookUp(activity, sel.text) } } }
    val looks = ToolLooks(toolInUse(current), tools)
    SelectionToolbar(looks, null, actions) { bar, area -> epubPlacement(sel.anchor, bar, area, gap, safe) }
}

/** True when two selection rects are the same place (within [tol] px); two nulls count as the same. */
internal fun sameSpot(a: EpubAnchor?, b: EpubAnchor?, tol: Float = SPOT_TOL_PX): Boolean {
    if (a == null || b == null) return a == b
    return abs(a.left - b.left) <= tol && abs(a.top - b.top) <= tol &&
        abs(a.right - b.right) <= tol && abs(a.bottom - b.bottom) <= tol
}

/** Full-size transparent box (for clamping) holding one floating surface placed by [epubPopupOrigin]. */
@Composable
internal fun PopupBox(anchor: EpubAnchor?, modifier: Modifier, content: @Composable () -> Unit) {
    var box by remember { mutableStateOf(IntSize.Zero) }
    var menu by remember { mutableStateOf(IntSize.Zero) }
    val gap = with(LocalDensity.current) { MenuGap.toPx() }
    val safe = rememberSafeArea()
    Box(Modifier.fillMaxSize().onSizeChanged { box = it }) {
        Surface(
            modifier = modifier
                .onSizeChanged { menu = it }
                .offset { epubPopupOrigin(anchor, menu, box, gap, safe) },
            shape = PanelShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 0.dp,
            shadowElevation = MenuElevation,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            content = content,
        )
    }
}

/** [epubPopupOrigin] plus the side the bar ended up on (its colour panel opens on the other side). */
internal fun epubPlacement(
    anchor: EpubAnchor?,
    menu: IntSize,
    box: IntSize,
    gap: Float,
    safe: EpubSafeArea = EpubSafeArea(),
): BarPlacement {
    val limit = box.height - safe.bottom
    val up = anchor?.let { it.top - menu.height - gap }
    val down = anchor?.let { it.bottom + gap }
    val above = up != null && up >= safe.top
    val other = (if (above) down else up)?.takeIf { it >= safe.top && it <= limit - menu.height }?.toInt()
    return BarPlacement(epubPopupOrigin(anchor, menu, box, gap, safe), above, safe.top, limit, other)
}

/**
 * Top-left of the popup: centred on [anchor], [gap] above its top; below its bottom when the top would leave the safe
 * area; no anchor = top centre. Always inside the box, [EpubSafeArea.side] from the left and right edges and clear of
 * the bars at the top and bottom, and off the marked text whenever either side has room.
 */
internal fun epubPopupOrigin(
    anchor: EpubAnchor?,
    menu: IntSize,
    box: IntSize,
    gap: Float,
    safe: EpubSafeArea = EpubSafeArea(),
): IntOffset {
    val minX = safe.side
    val maxX = (box.width - menu.width - safe.side).coerceAtLeast(minX)
    val limit = box.height - safe.bottom
    val maxY = (limit - menu.height).coerceAtLeast(safe.top)
    if (anchor == null) return IntOffset(((minX + maxX) * HALF).toInt(), safe.top)
    val x = ((anchor.left + anchor.right) * HALF - menu.width * HALF).toInt().coerceIn(minX, maxX)
    val above = anchor.top - menu.height - gap
    val below = anchor.bottom + gap
    val y = if (above >= safe.top) above else below
    return IntOffset(x, y.toInt().coerceIn(safe.top, maxY))
}

private suspend fun readSelection(activity: FragmentActivity): EpubPicked? {
    val selection = EpubFragmentHost.navigator(activity)?.currentSelection() ?: return null
    val anchor = selection.rect?.let {
        EpubAnchor(it.left.toFloat(), it.top.toFloat(), it.right.toFloat(), it.bottom.toFloat())
    }
    return EpubPicked(encodeLocator(selection.locator), selection.locator.text.highlight.orEmpty(), anchor)
}
