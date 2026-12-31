package com.paperly.app.feature.scanner

import android.graphics.Bitmap
import com.paperly.app.domain.scanner.PaperDetector
import com.paperly.app.domain.scanner.ScanQuad
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val DETECT_SIDE = 200

/** The starting crop frame around the paper in [source]; null = leave the whole picture. */
internal suspend fun suggestCrop(source: Bitmap): ScanQuad? = withContext(Dispatchers.Default) {
    val scale = DETECT_SIDE.toFloat() / maxOf(source.width, source.height)
    val w = maxOf(1, (source.width * scale).toInt())
    val h = maxOf(1, (source.height * scale).toInt())
    val small = Bitmap.createScaledBitmap(source, w, h, true)
    val px = IntArray(w * h)
    small.getPixels(px, 0, w, 0, 0, w, h)
    if (small !== source) small.recycle()
    PaperDetector.detect(px, w, h)
}
