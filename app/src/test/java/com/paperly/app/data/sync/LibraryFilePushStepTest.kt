package com.paperly.app.data.sync

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.room.Room
import com.paperly.app.core.database.DocumentEntity
import com.paperly.app.core.database.PaperlyDatabase
import com.paperly.app.core.database.SyncItemEntity
import com.paperly.app.core.model.SyncEntityType
import com.paperly.app.core.model.SyncItemState
import com.paperly.app.core.model.SyncOperation
import com.paperly.app.domain.sync.RemoteResult
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
class LibraryFilePushStepTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var db: PaperlyDatabase
    private lateinit var settings: DataStore<Preferences>
    private lateinit var dir: File
    private val cloud = FakeLibraryCloudFiles()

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

    private fun step() = libraryPush(db, DirDocumentFiles(dir), cloud, settings)

    private fun item(op: String, id: String = "d1") = SyncItemEntity(
        syncId = "file:$id",
        entityType = SyncEntityType.FILE,
        entityId = id,
        operation = op,
        state = SyncItemState.QUEUED,
        createdAt = 1,
        updatedAt = 1,
    )

    private fun doc(type: String, id: String = "d1") = DocumentEntity(
        documentId = id,
        title = "T",
        type = type,
        sizeBytes = 1,
        checksum = "c1",
        createdAt = 1,
        updatedAt = 2,
    )

    private suspend fun switchOn() = settings.edit { it[SyncPrefs.LIBRARY_FILES] = true }

    @Test
    fun switchedOffNothingLeavesThePhone() = runBlocking {
        db.documentDao().insert(doc("pdf"))
        File(dir, "d1").writeText("x")
        assertEquals(RemoteResult.OK, step().sync(item(SyncOperation.PUT)))
        assertEquals(RemoteResult.OK, step().sync(item(SyncOperation.DELETE)))
        assertTrue(cloud.puts.isEmpty() && cloud.deletes.isEmpty())
    }

    @Test
    fun aBookIsSentWithItsChecksum() = runBlocking {
        switchOn()
        db.documentDao().insert(doc("epub"))
        File(dir, "d1").writeText("x")
        assertEquals(RemoteResult.OK, step().sync(item(SyncOperation.PUT)))
        assertEquals(listOf("d1:c1:T"), cloud.puts)
    }

    @Test
    fun scannedPdfsMissingFilesAndMissingRowsAreDoneWithoutACall() = runBlocking {
        switchOn()
        db.documentDao().insert(doc("scanned-pdf", "s1"))
        File(dir, "s1").writeText("x")
        db.documentDao().insert(doc("pdf", "p1")) // no file on disk
        assertEquals(RemoteResult.OK, step().sync(item(SyncOperation.PUT, "s1")))
        assertEquals(RemoteResult.OK, step().sync(item(SyncOperation.PUT, "p1")))
        assertEquals(RemoteResult.OK, step().sync(item(SyncOperation.PUT, "nobody")))
        assertTrue(cloud.puts.isEmpty())
    }

    @Test
    fun aDeleteRemovesTheCloudCopyAndAFailureIsPassedOn() = runBlocking {
        switchOn()
        assertEquals(RemoteResult.OK, step().sync(item(SyncOperation.DELETE)))
        cloud.result = RemoteResult.RETRY
        assertEquals(RemoteResult.RETRY, step().sync(item(SyncOperation.DELETE)))
        assertEquals(listOf("d1", "d1"), cloud.deletes)
    }
}
