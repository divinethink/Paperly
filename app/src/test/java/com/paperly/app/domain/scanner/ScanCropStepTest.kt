package com.paperly.app.domain.scanner

import org.junit.Assert.assertEquals
import org.junit.Test

class ScanCropStepTest {
    @Test fun anOrdinaryEditorLeavesTheCropStep() {
        assertEquals(CropNext.TOGGLE, cropNextAction(stepThrough = false, cropping = true, current = 0, pageCount = 5))
        assertEquals(CropNext.TOGGLE, cropNextAction(stepThrough = true, cropping = false, current = 0, pageCount = 5))
    }

    @Test fun aFreshScanMovesToTheNextPageAndSavesAfterTheLast() {
        assertEquals(CropNext.NEXT_PAGE, cropNextAction(true, true, current = 0, pageCount = 10))
        assertEquals(CropNext.NEXT_PAGE, cropNextAction(true, true, current = 8, pageCount = 10))
        assertEquals(CropNext.SAVE, cropNextAction(true, true, current = 9, pageCount = 10))
    }

    @Test fun batchLookIsBlackAndWhiteOrTheChosenFilter() {
        assertEquals(ScanFilter.BW, batchLook(ScanFilter.DOCS, blackWhite = true))
        assertEquals(ScanFilter.DOCS, batchLook(ScanFilter.DOCS, blackWhite = false))
    }
}
