package com.paperly.app.domain.scanner

/** What the crop step's "Next" button does. */
enum class CropNext { TOGGLE, NEXT_PAGE, SAVE }

/**
 * A fresh multi-page scan walks through the crop step page by page ([stepThrough]) and saves after the last page;
 * every other case simply leaves the crop step for the filter step ([CropNext.TOGGLE]).
 */
fun cropNextAction(stepThrough: Boolean, cropping: Boolean, current: Int, pageCount: Int): CropNext = when {
    !stepThrough || !cropping -> CropNext.TOGGLE
    current < pageCount - 1 -> CropNext.NEXT_PAGE
    else -> CropNext.SAVE
}

/** The "Color" choice of the batch question. */
enum class BatchColor { COLOR, GRAY, BW }

/** The one look a batch choice gives every page: gray and black-and-white replace the filter. */
fun batchLook(filter: ScanFilter, color: BatchColor): ScanFilter = when (color) {
    BatchColor.COLOR -> filter
    BatchColor.GRAY -> ScanFilter.GRAY
    BatchColor.BW -> ScanFilter.BW
}

/** One look for the pages from position [start] on; the pages before it are left as they are. */
fun List<ScanEditPage>.withFilterFrom(start: Int, value: ScanFilter): List<ScanEditPage> =
    mapIndexed { position, page -> if (position < start) page else page.withFilter(value) }
