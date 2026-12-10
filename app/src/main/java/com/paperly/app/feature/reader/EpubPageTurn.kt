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
