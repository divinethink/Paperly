package com.paperly.app.core.file

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DeviceRecentHistoryTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun entry(
        checksum: String,
        openedAt: Long,
        page: Int? = null,
        kind: RecentKind = RecentKind.PDF,
    ): DeviceRecent {
        val safe = checksum.filter { it.isLetterOrDigit() }
        val file = tmp.newFile("$safe-${kind.key}.${kind.ext}").apply { writeText("%PDF-$safe") }
        return DeviceRecent(kind, "Book $checksum", checksum, openedAt, page, file)
    }

    private fun historyDir() = File(tmp.root, "history")

    @Test
    fun archivedEntryIsListedWithTitleAndPage() {
        val dir = historyDir()
        assertTrue(archiveEntry(dir, entry("ab12", 5L, page = 3)))
        val listed = listHistory(dir, RecentKind.PDF).single()
        assertEquals("Book ab12", listed.title)
        assertEquals(3, listed.page)
        assertEquals("%PDF-ab12", listed.file.readText())
        assertTrue(listHistory(dir, RecentKind.EPUB).isEmpty())
    }

    @Test
    fun listIsNewestFirstAndRemoveDeletesBothFiles() {
        val dir = historyDir()
        archiveEntry(dir, entry("aa", 1L))
        archiveEntry(dir, entry("bb", 2L))
        assertEquals(listOf("bb", "aa"), listHistory(dir, RecentKind.PDF).map { it.checksum })
        removeHistoryEntry(dir, RecentKind.PDF, "bb")
        assertNull(readHistoryEntry(dir, RecentKind.PDF, "bb"))
        assertFalse(historyFile(dir, RecentKind.PDF, "bb").exists())
        assertEquals(listOf("aa"), listHistory(dir, RecentKind.PDF).map { it.checksum })
    }

    @Test
    fun trimKeepsNewestWithinPerKindLimit() {
        val dir = historyDir()
        (1..12).forEach { archiveEntry(dir, entry("%02x".format(it), it.toLong())) }
        trimHistory(dir, setOf(RecentKind.PDF), 0L) // the current file takes one of the ten places
        val kept = listHistory(dir, RecentKind.PDF)
        assertEquals(MAX_RECENT_PER_KIND - 1, kept.size)
        assertEquals(12L, kept.first().openedAt)
        assertEquals(4L, kept.last().openedAt)
    }

    @Test
    fun unsafeChecksumIsRefused() {
        val dir = historyDir()
        assertFalse(archiveEntry(dir, entry("../evil", 1L)))
        assertNull(readHistoryEntry(dir, RecentKind.PDF, "../evil"))
    }
}
