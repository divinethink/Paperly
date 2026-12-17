package com.paperly.app.feature.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import com.paperly.app.core.ui.VolumeKeyPaging
import kotlinx.coroutines.launch
import org.readium.r2.shared.ExperimentalReadiumApi

/** While on screen and [enabled], the volume keys turn the EPUB page (down = forward, up = back). */
@OptIn(ExperimentalReadiumApi::class)
@Composable
internal fun EpubVolumeKeyEffect(enabled: Boolean) {
    val activity = LocalContext.current as FragmentActivity
    val scope = rememberCoroutineScope()
    DisposableEffect(enabled, scope) {
        if (enabled) {
            VolumeKeyPaging.handler = { forward ->
                scope.launch {
                    val navigator = EpubFragmentHost.navigator(activity) ?: return@launch
                    if (forward) navigator.goForward() else navigator.goBackward()
                }
            }
        }
        onDispose { if (enabled) VolumeKeyPaging.handler = null }
    }
}

private const val EDGE_PART = 0.2f // each side; the middle 60% never turns the page

/** -1 = left edge, 1 = right edge, 0 = the middle (a tap there only shows or hides the bars). */
internal fun tapSide(x: Float, width: Int): Int = when {
    width <= 0 -> 0
    x < width * EDGE_PART -> -1
    x > width * (1f - EDGE_PART) -> 1
    else -> 0
}
