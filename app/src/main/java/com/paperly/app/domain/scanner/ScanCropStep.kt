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

/** The one look a batch choice gives every page: black-and-white replaces the filter. */
fun batchLook(filter: ScanFilter, blackWhite: Boolean): ScanFilter = if (blackWhite) ScanFilter.BW else filter
