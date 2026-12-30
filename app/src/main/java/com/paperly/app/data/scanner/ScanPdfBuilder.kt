package com.paperly.app.data.scanner

import android.content.Context
import android.graphics.Bitmap
import com.paperly.app.domain.scanner.ScanEditPage
import com.paperly.app.domain.scanner.ScanOutputSize
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Builds a PDF with one JPEG per page (PdfBox, DCT-embedded: small files; android.graphics.pdf would store raw
 * pixels). Pages are rendered a few at a time when memory allows; PdfBox runs in temp-file mode.
 */
@Singleton
class ScanPdfBuilder @Inject constructor(@ApplicationContext private val context: Context) {

    /** [source] gives the image file of an editor page. Throws on any failure; the caller owns [out]'s cleanup. */
    fun build(out: File, pages: List<ScanEditPage>, size: ScanOutputSize, source: (ScanEditPage) -> File) {
        PDFBoxResourceLoader.init(context)
        val files = pages.map(source)
        val runtime = Runtime.getRuntime()
        val workers = pageWorkers(size.maxSide, runtime.maxMemory(), runtime.availableProcessors())
        PDDocument(MemoryUsageSetting.setupTempFileOnly()).use { doc ->
            inOrder(pages.size, workers, { tryEncode(files[it], pages[it], size) }) { index, jpeg, settle ->
                // short of memory while pages ran side by side: wait for the others, then this page alone
                addJpeg(doc, jpeg ?: settle().let { encodeAlone(files[index], pages[index], size) })
            }
            doc.save(out)
        }
    }

    /**
     * The first PDF of new pictures (nothing edited yet): an upright JPEG goes in as it is, without decoding and
     * re-encoding it; any other picture is rendered as before.
     */
    fun buildUnedited(out: File, files: List<File>, size: ScanOutputSize) {
        PDFBoxResourceLoader.init(context)
        PDDocument(MemoryUsageSetting.setupTempFileOnly()).use { doc ->
            files.forEachIndexed { index, file ->
                val asItIs = ScanPageRenderer.isUprightJpeg(file)
                val jpeg = if (asItIs) file.readBytes() else encodeAlone(file, ScanEditPage(index), size)
                addJpeg(doc, jpeg)
            }
            doc.save(out)
        }
    }

    /** null = out of memory. */
    private fun tryEncode(file: File, page: ScanEditPage, size: ScanOutputSize): ByteArray? = try {
        jpegOf(ScanPageRenderer.renderFile(file, page, size.maxSide), size.jpegQuality)
    } catch (ignored: OutOfMemoryError) {
        null
    }

    /** One page on its own; out of memory -> one retry at the safer size. */
    private fun encodeAlone(file: File, page: ScanEditPage, size: ScanOutputSize): ByteArray =
        tryEncode(file, page, size) ?: size.saferOnMemory().let { safer ->
            if (safer == null) throw OutOfMemoryError("Page does not fit in memory")
            jpegOf(ScanPageRenderer.renderFile(file, page, safer.maxSide), safer.jpegQuality)
        }

    private fun jpegOf(bitmap: Bitmap, quality: Int): ByteArray = try {
        ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, quality, it) }.toByteArray()
    } finally {
        bitmap.recycle()
    }

    /** One page image as a JPEG page (also used to shrink a PDF for Share / Save). */
    internal fun addPage(doc: PDDocument, bitmap: Bitmap, quality: Int) {
        val jpeg = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, quality, it) }
        addJpeg(doc, jpeg.toByteArray())
    }

    private fun addJpeg(doc: PDDocument, jpeg: ByteArray) {
        val image = JPEGFactory.createFromByteArray(doc, jpeg)
        val scale = PAGE_LONG_SIDE_PT / maxOf(image.width, image.height)
        val width = image.width * scale
        val height = image.height * scale
        val page = PDPage(PDRectangle(width, height))
        doc.addPage(page)
        PDPageContentStream(doc, page).use { it.drawImage(image, 0f, 0f, width, height) }
    }

    private companion object {
        const val PAGE_LONG_SIDE_PT = 842f // A4 long side in points; the image keeps its own aspect ratio
    }
}
