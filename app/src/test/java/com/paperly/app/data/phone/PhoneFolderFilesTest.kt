package com.paperly.app.data.phone

import com.paperly.app.core.file.RecentKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneFolderFilesTest {
    private fun file(name: String, modified: Long, mime: String? = null) =
        PhoneFile("content://x/$name", name, mime, modified, 10L)

    @Test
    fun keepsOnlyTheAskedKindNewestFirst() {
        val rows = listOf(
            file("old.pdf", 1),
            file("Book.EPUB", 5),
            file("new.PDF", 9),
            file("note.txt", 7),
        )
        assertEquals(listOf("new.PDF", "old.pdf"), selectPhoneFiles(rows, RecentKind.PDF).map { it.name })
        assertEquals(listOf("Book.EPUB"), selectPhoneFiles(rows, RecentKind.EPUB).map { it.name })
    }

    @Test
    fun sameTimeSortsByName() {
        val rows = listOf(file("b.pdf", 3), file("A.pdf", 3))
        assertEquals(listOf("A.pdf", "b.pdf"), selectPhoneFiles(rows, RecentKind.PDF).map { it.name })
    }

    @Test
    fun typeMatchesWhenTheNameHasNoExtension() {
        assertTrue(isPhoneKind("scan", "application/pdf", RecentKind.PDF))
        assertFalse(isPhoneKind("scan", "application/pdf", RecentKind.EPUB))
        assertFalse(isPhoneKind(null, null, RecentKind.PDF))
    }

    @Test
    fun longListIsCut() {
        val rows = (1..MAX_PHONE_FILES + 20).map { file("f$it.pdf", it.toLong()) }
        val picked = selectPhoneFiles(rows, RecentKind.PDF)
        assertEquals(MAX_PHONE_FILES, picked.size)
        assertEquals("f${MAX_PHONE_FILES + 20}.pdf", picked.first().name)
    }

    @Test
    fun folderListRoundTripsWithoutDuplicates() {
        val raw = encodeFolders(listOf("content://a", "content://b", "content://a"))
        assertEquals(listOf("content://a", "content://b"), decodeFolders(raw))
        assertEquals(emptyList<String>(), decodeFolders(null))
    }

    @Test
    fun addingRespectsTheLimit() {
        assertEquals(listOf("a", "b"), withFolder(listOf("a"), "b"))
        assertEquals(listOf("a"), withFolder(listOf("a"), "a"))
        assertNull(withFolder(listOf("a", "b"), "c", max = 2))
        assertEquals(listOf("a", "b"), withFolder(listOf("a", "b"), "b", max = 2))
    }
}
