package com.paperly.app.feature.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class EpubChapterLeftTest {
    @Test
    fun halfReadChapterLeavesHalfOfItsShare() {
        assertEquals(0.1f, chapterLeft(0.2f, 0.5), 0.0001f)
        assertEquals(0.2f, chapterLeft(0.2f, null), 0.0001f)
    }
}
