package com.paperly.app.data.sync

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.paperly.app.core.database.PaperlyDatabase
import com.paperly.app.core.file.DocumentFileStore
import com.paperly.app.data.backup.BackupExtrasStore

internal fun libraryLocal(db: PaperlyDatabase, files: DocumentFileStore) = LibraryLocalBooks(
    db.documentDao(),
    db.trashDao(),
    db.cloudSyncDao(),
    db.syncItemDao(),
    files,
    BackupExtrasStore(db),
)

internal fun libraryPush(
    db: PaperlyDatabase,
    files: DocumentFileStore,
    cloud: FakeLibraryCloudFiles,
    settings: DataStore<Preferences>,
) = LibraryFilePushStep(
    db.documentDao(),
    files,
    cloud,
    settings,
    LibraryBase(settings),
    libraryLocal(db, files),
)

internal fun libraryPull(
    db: PaperlyDatabase,
    files: DocumentFileStore,
    cloud: FakeLibraryCloudFiles,
    queue: RecordingSyncQueue,
    settings: DataStore<Preferences>,
) = LibraryFilePullStep(cloud, libraryLocal(db, files), LibraryBase(settings), queue, settings)
