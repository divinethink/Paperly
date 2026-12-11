package com.paperly.app.feature.reader

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import com.paperly.app.domain.reader.ReaderComfort

private const val EXTRA_DIM_MAX_ALPHA = 0.6f

private val grayscaleEffect by lazy {
    val matrix = ColorMatrix().apply { setSaturation(0f) }
    RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(matrix)).asComposeRenderEffect()
}

/** Black veil over the whole reader (dims below the screen's own minimum); touches pass through to the page. */
@Composable
internal fun ExtraDimOverlay(comfort: ReaderComfort) {
    if (comfort.extraDim > 0f) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = comfort.extraDim * EXTRA_DIM_MAX_ALPHA)))
    }
}

/** Draws the content without colour (e-ink look); the page, not the saved colours of marks, is what changes. */
internal fun Modifier.grayscaleIf(enabled: Boolean): Modifier =
    if (enabled) graphicsLayer { renderEffect = grayscaleEffect } else this
