package com.paperly.app.feature.reader

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EpubScrollLockTest {
    @Test
    fun verticalAndSlantedDragsStayScrolls() {
        assertTrue(isScrollDrag(0f, -200f))
        assertTrue(isScrollDrag(-150f, -200f))
    }

    @Test
    fun clearlySidewaysSwipeStillChangesChapter() {
        assertFalse(isScrollDrag(-200f, 40f))
    }
}
