package com.paperly.app.core.crash

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CrashMarkerTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun consumeReturnsNullWhenNoMarker() {
        assertNull(CrashMarker.forApp(tmp.root).consume())
    }

    @Test
    fun recordThenConsumeReturnsInfoOnceAndClears() {
        val marker = CrashMarker.forApp(tmp.root)
        marker.record(1234L, IllegalStateException("secret document text"))

        val info = marker.consume()
        assertEquals(CrashInfo(1234L, "java.lang.IllegalStateException"), info)
        assertNull(marker.consume())
        assertFalse(File(tmp.root, "last_crash.marker").exists())
    }

    @Test
    fun markerNeverStoresExceptionMessage() {
        CrashMarker.forApp(tmp.root).record(1L, RuntimeException("private content"))
        assertFalse(File(tmp.root, "last_crash.marker").readText().contains("private content"))
    }

    @Test
    fun traceStaysAfterConsumeAndHasNoMessages() {
        val marker = CrashMarker.forApp(tmp.root)
        marker.record(1L, RuntimeException("private content", IllegalStateException("book title")))
        marker.consume()

        val trace = marker.lastTrace().orEmpty()
        assertTrue(trace.contains("caused by java.lang.IllegalStateException"))
        assertFalse(trace.contains("private content"))
        assertFalse(trace.contains("book title"))
    }

    @Test
    fun corruptMarkerIsIgnoredAndRemoved() {
        val file = File(tmp.root, "last_crash.marker").apply { writeText("not-a-number") }
        assertNull(CrashMarker(file).consume())
        assertFalse(file.exists())
    }
}
