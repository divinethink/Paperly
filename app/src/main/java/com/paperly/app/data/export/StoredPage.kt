package com.paperly.app.data.export

import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import kotlin.math.abs

private const val SHAPE_TOLERANCE = 0.01f

/**
 * The picture kept on a scan page. [width] = its pixel width (0 = the page is not one picture); [jpeg] = its own
 * bytes when the page shows exactly that picture (no highlights, not turned), else null and the page is rendered.
 */
internal class StoredPage(val width: Int, val jpeg: ByteArray?)

internal fun PDDocument.storedPage(index: Int): StoredPage {
    val page = getPage(index)
    val image = page.onlyImage() ?: return StoredPage(0, null)
    val jpeg = if (page.showsAsItIs(image)) image.getCOSObject().createRawInputStream().use { it.readBytes() } else null
    return StoredPage(image.width, jpeg)
}

private fun PDPage.onlyImage(): PDImageXObject? {
    val resources = getResources() ?: return null
    return resources.getXObjectNames().mapNotNull { resources.getXObject(it) as? PDImageXObject }.singleOrNull()
}

private fun PDPage.showsAsItIs(image: PDImageXObject): Boolean {
    val pageShape = getMediaBox().getWidth() / getMediaBox().getHeight()
    val sameShape = abs(pageShape - image.width.toFloat() / image.height) < SHAPE_TOLERANCE
    val plainJpeg = image.getCOSObject().getFilters() == COSName.DCT_DECODE
    return getRotation() == 0 && getAnnotations().isEmpty() && sameShape && plainJpeg
}
