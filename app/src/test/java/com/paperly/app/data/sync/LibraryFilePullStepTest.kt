package com.paperly.app.data.sync

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.room.Room
import com.paperly.app.core.database.DocumentEntity
import com.paperly.app.core.database.PaperlyDatabase
import com.paperly.app.domain.sync.CloudBook
import com.paperly.app.domain.sync.LibraryListing
import com.paperly.app.domain.sync.RemoteResult
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LibraryFilePullStepTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var db: PaperlyDatabase
    private lateinit var settings: DataStore<Preferences>
    private lateinit var dir: File
    private val cloud = FakeLibraryCloudFiles()
    private val queue = RecordingSyncQueue()

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            PaperlyDatabase::class.java,
        ).allowMainThreadQueries().build()
        settings = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.Unconfined + Job())) {
            File(tmp.newFolder(), "s.preferences_pb")
        }
        dir = tmp.newFolder()
    }

    @After
    fun tearDown() = db.close()

    private fun step() = libraryPull(db, DirDocumentFiles(dir), cloud, queue, settings)

    private fun sha(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    /** A book in the cloud with [text] as content. */
    private fun remote(id: String, text: String): CloudBook {
        val bytes = text.toByteArray()
        cloud.contents["f-$id"] = bytes
        return CloudBook(id, "Title $id", "pdf", bytes.size.toLong(), sha(bytes), "f-$id")
    }

    private fun list(vararg books: CloudBook, complete: Boolean = true) {
        cloud.listing = LibraryListing(RemoteResult.OK, books.toList(), complete)
    }

    private suspend fun switchOn() = settings.edit { it[SyncPrefs.LIBRARY_FILES] = true }

    private suspend fun localBook(id: String, text: String): DocumentEntity {
        val bytes = text.toByteArray()
        File(dir, id).writeBytes(bytes)
        val entity = DocumentEntity(
            documentId = id,
            title = "Mine $id",
            type = "pdf",
            sizeBytes = bytes.size.toLong(),
            checksum = sha(bytes),
            createdAt = 1,
            updatedAt = 2,
        )
        db.documentDao().insert(entity)
        return entity
    }

    @Test
    fun switchedOffNothingIsListed() = runBlocking {
        list(remote("b1", "one"))
        assertTrue(step().pull("u1"))
        assertNull(db.documentDao().getById("b1"))
    }

    @Test
    fun aNewBookIsDownloadedWithItsOwnIdTitleAndChecksum() = runBlocking {
        switchOn()
        val book = remote("b1", "one")
        list(book)
        cloud.marks["b1"] = "not json" // unreadable marks must not stop the book
        assertTrue(step().pull("u1"))
        val row = db.documentDao().getById("b1")
        assertNotNull(row)
        assertEquals("Title b1", row!!.title)
        assertEquals(book.sha256, row.checksum)
        assertEquals("one", File(dir, "b1").readText())
        assertTrue(queue.changed.isEmpty()) // nothing is sent back
    }

    @Test
    fun aDamagedDownloadLeavesNoTraceAndAsksForARetry() = runBlocking {
        switchOn()
        val book = remote("b1", "one")
        cloud.contents["f-b1"] = "other".toByteArray()
        list(book)
        assertFalse(step().pull("u1"))
        assertNull(db.documentDao().getById("b1"))
        assertFalse(File(dir, "b1").exists())
    }

    @Test
    fun aNewerFileFromTheOtherDeviceReplacesTheUnchangedLocalOne() = runBlocking {
        switchOn()
        val mine = localBook("b1", "old")
        list(CloudBook("b1", "T", "pdf", 3, mine.checksum, "x"))
        assertTrue(step().pull("u1")) // equal: base is learned
        val book = remote("b1", "new version")
        list(book)
        assertTrue(step().pull("u1"))
        assertEquals("new version", File(dir, "b1").readText())
        assertEquals(book.sha256, db.documentDao().getById("b1")!!.checksum)
        assertTrue(queue.changed.isEmpty())
    }

    @Test
    fun whenBothChangedBothVersionsAreKept() = runBlocking {
        switchOn()
        val mine = localBook("b1", "old")
        list(CloudBook("b1", "T", "pdf", 3, mine.checksum, "x"))
        step().pull("u1") // base = old
        val edited = "my edit".toByteArray()
        File(dir, "b1").writeBytes(edited)
        db.cloudSyncDao().replaceFile("b1", sha(edited), edited.size.toLong(), 5, mine.storageState)
        list(remote("b1", "their edit"))
        assertTrue(step().pull("u1"))
        assertEquals("my edit", File(dir, "b1").readText())
        val copy = db.documentDao().findActiveByChecksum(sha("their edit".toByteArray()))
        assertNotNull(copy)
        assertTrue(copy!!.documentId != "b1" && copy.title.startsWith("Title b1"))
        assertTrue(queue.changed.containsAll(listOf("b1", copy.documentId)))
    }

    @Test
    fun aBookTheOtherDeviceDeletedGoesToTrashButOnlyIfWeSawItInTheCloudBefore() = runBlocking {
        switchOn()
        val mine = localBook("b1", "one")
        localBook("new1", "not uploaded yet")
        val seen = CloudBook("b1", "T", "pdf", 3, mine.checksum, "x")
        val other = remote("b2", "two")
        list(seen, other)
        step().pull("u1") // b1 is known now; b2 downloaded
        list(other)
        assertTrue(step().pull("u1"))
        assertNotNull(db.documentDao().getById("b1")!!.deletedAt)
        assertNull(db.documentDao().getById("new1")!!.deletedAt)
        assertNull(db.documentDao().getById("b2")!!.deletedAt)
    }

    @Test
    fun anEmptyOrPartlyReadFolderDeletesNothing() = runBlocking {
        switchOn()
        val mine = localBook("b1", "one")
        list(CloudBook("b1", "T", "pdf", 3, mine.checksum, "x"))
        step().pull("u1")
        list()
        assertTrue(step().pull("u1"))
        list(remote("b2", "two"), complete = false)
        assertTrue(step().pull("u1"))
        assertNull(db.documentDao().getById("b1")!!.deletedAt)
    }

    @Test
    fun aNewAccountStartsWithoutHistory() = runBlocking {
        switchOn()
        val mine = localBook("b1", "one")
        list(CloudBook("b1", "T", "pdf", 3, mine.checksum, "x"))
        step().pull("u1")
        list(remote("b2", "two"))
        assertTrue(step().pull("u2")) // another account: b1 was never seen there
        assertNull(db.documentDao().getById("b1")!!.deletedAt)
    }
}
