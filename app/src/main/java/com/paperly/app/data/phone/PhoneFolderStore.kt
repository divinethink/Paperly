package com.paperly.app.data.phone

import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.provider.DocumentsContract
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.paperly.app.core.file.RecentKind
import com.paperly.app.data.backup.folderLabelOf
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val FOLDERS = stringPreferencesKey("phone_folders")
private val LAST_FOLDER = stringPreferencesKey("phone_folder_last")

// the Backup "This device" folder: its permission must never be released from here
private val BACKUP_FOLDER = stringPreferencesKey("backup_device_folder")
private const val READ = Intent.FLAG_GRANT_READ_URI_PERMISSION
private const val DOC_ID = DocumentsContract.Document.COLUMN_DOCUMENT_ID
private const val DOC_NAME = DocumentsContract.Document.COLUMN_DISPLAY_NAME
private const val DOC_MIME = DocumentsContract.Document.COLUMN_MIME_TYPE
private const val DOC_MODIFIED = DocumentsContract.Document.COLUMN_LAST_MODIFIED
private const val DOC_SIZE = DocumentsContract.Document.COLUMN_SIZE
private val COLUMNS = arrayOf(DOC_ID, DOC_NAME, DOC_MIME, DOC_MODIFIED, DOC_SIZE)

/**
 * "Open from phone": folders on this phone chosen once through the system folder picker. Only reading is asked for
 * (the system keeps the permission across restarts); nothing is written to a folder and no file is copied here.
 * Also remembers the last folder, which is where the picker and the list start next time.
 */
@Singleton
class PhoneFolderStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: DataStore<Preferences>,
) {
    val folders: Flow<List<PhoneFolder>> = settings.data.map { prefs ->
        decodeFolders(prefs[FOLDERS]).map { PhoneFolder(it, labelOf(it)) }
    }

    /** The folder used last, or null. */
    val last: Flow<String?> = settings.data.map { it[LAST_FOLDER] }

    /** true = the folder is kept (and is now the last one); false = the list is full ([MAX_PHONE_FOLDERS]). */
    suspend fun add(tree: Uri): Boolean {
        val uri = tree.toString()
        val updated = withFolder(decodeFolders(settings.data.first()[FOLDERS]), uri) ?: return false
        withContext(Dispatchers.IO) {
            runCatching { context.contentResolver.takePersistableUriPermission(tree, READ) }
        }
        settings.edit {
            it[FOLDERS] = encodeFolders(updated)
            it[LAST_FOLDER] = uri
        }
        return true
    }

    suspend fun select(uri: String) {
        settings.edit { it[LAST_FOLDER] = uri }
    }

    /** Takes the folder off the list and gives its read permission back (unless Backup uses the same folder). */
    suspend fun remove(uri: String) {
        val prefs = settings.data.first()
        if (prefs[BACKUP_FOLDER] != uri) {
            withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.releasePersistableUriPermission(Uri.parse(uri), READ) }
            }
        }
        val rest = decodeFolders(prefs[FOLDERS]) - uri
        settings.edit {
            it[FOLDERS] = encodeFolders(rest)
            if (it[LAST_FOLDER] == uri) {
                val next = rest.lastOrNull()
                if (next != null) it[LAST_FOLDER] = next else it.remove(LAST_FOLDER)
            }
        }
    }

    /** The PDF/EPUB files and sub-folders directly inside [folder] (or its sub-folder [dirId]); files newest first. */
    suspend fun list(
        folder: String,
        kind: RecentKind,
        dirId: String? = null,
    ): PhoneListing = withContext(Dispatchers.IO) {
        try {
            query(Uri.parse(folder), kind, dirId)?.let { (rows, dirs) ->
                PhoneListing.Ready(selectPhoneFiles(rows, kind), dirs.sortedBy { it.name.lowercase() })
            } ?: PhoneListing.Unavailable
        } catch (e: SecurityException) {
            PhoneListing.Unavailable // the permission was taken away
        } catch (e: IllegalArgumentException) {
            PhoneListing.Unavailable // the folder no longer exists
        } catch (e: IOException) {
            PhoneListing.Unavailable
        }
    }

    /** Where the system picker opens: the last folder's own location, null = its default. */
    fun pickerStart(last: String?): Uri? {
        if (last == null) return null
        return runCatching {
            val tree = Uri.parse(last)
            DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        }.getOrNull()
    }

    private fun labelOf(uri: String): String = try {
        folderLabelOf(DocumentsContract.getTreeDocumentId(Uri.parse(uri)))
    } catch (e: IllegalArgumentException) {
        uri
    }

    private fun query(tree: Uri, kind: RecentKind, dirId: String?): Pair<List<PhoneFile>, List<PhoneDir>>? {
        val parent = dirId ?: DocumentsContract.getTreeDocumentId(tree)
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parent)
        val files = mutableListOf<PhoneFile>()
        val dirs = mutableListOf<PhoneDir>()
        val read = context.contentResolver.query(children, COLUMNS, null, null, null)?.use { c ->
            while (c.moveToNext()) addRow(c, tree, kind, files, dirs)
        }
        return if (read == null) null else files to dirs
    }

    private fun addRow(
        c: Cursor,
        tree: Uri,
        kind: RecentKind,
        files: MutableList<PhoneFile>,
        dirs: MutableList<PhoneDir>,
    ) {
        val mime = c.getString(c.getColumnIndexOrThrow(DOC_MIME))
        if (mime != DocumentsContract.Document.MIME_TYPE_DIR) {
            rowOf(c, tree, kind)?.let { files.add(it) }
            return
        }
        val id = c.getString(c.getColumnIndexOrThrow(DOC_ID))
        dirs.add(PhoneDir(id, c.getString(c.getColumnIndexOrThrow(DOC_NAME)).orEmpty()))
    }

    /** One folder entry as a [PhoneFile]; null = not a [kind] file. */
    private fun rowOf(c: Cursor, tree: Uri, kind: RecentKind): PhoneFile? {
        val name = c.getString(c.getColumnIndexOrThrow(DOC_NAME))
        val mime = c.getString(c.getColumnIndexOrThrow(DOC_MIME))
        if (!isPhoneKind(name, mime, kind)) return null
        val id = c.getString(c.getColumnIndexOrThrow(DOC_ID))
        val modified = c.getLong(c.getColumnIndexOrThrow(DOC_MODIFIED))
        val size = c.getLong(c.getColumnIndexOrThrow(DOC_SIZE))
        val uri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
        return PhoneFile(uri.toString(), name.orEmpty(), mime, modified, size)
    }
}
