package com.paperly.app.feature.library

import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paperly.app.R
import com.paperly.app.core.file.QuickStage
import com.paperly.app.core.file.QuickViewStore
import com.paperly.app.core.file.RecentKind
import com.paperly.app.data.phone.MAX_PHONE_FOLDERS
import com.paperly.app.data.phone.PhoneDir
import com.paperly.app.data.phone.PhoneFile
import com.paperly.app.data.phone.PhoneFolder
import com.paperly.app.data.phone.PhoneFolderStore
import com.paperly.app.data.phone.PhoneListing
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the folder list area shows. */
sealed interface PhoneFiles {
    data object NoFolder : PhoneFiles
    data object Loading : PhoneFiles
    data class Ready(val files: List<PhoneFile>, val dirs: List<PhoneDir> = emptyList()) : PhoneFiles
    data object Unavailable : PhoneFiles
}

enum class PhoneMessage(@StringRes val res: Int) {
    OpenFailed(R.string.phone_open_failed),
    TooManyFolders(R.string.phone_too_many_folders),
}

data class PhoneUi(
    val folders: List<PhoneFolder> = emptyList(),
    val selected: String? = null,
    val files: PhoneFiles = PhoneFiles.NoFolder,
    /** Sub-folders entered so far inside [selected] (empty = the folder itself). */
    val path: List<PhoneDir> = emptyList(),
    /** Where the system folder picker opens (the last folder), null = its default. */
    val pickerStart: Uri? = null,
    val opening: Boolean = false,
    val message: PhoneMessage? = null,
) {
    val canAdd: Boolean get() = folders.size < MAX_PHONE_FOLDERS
}

/**
 * "Open from phone": the remembered folders and the PDF/EPUB files in the chosen one. A tapped file goes through
 * [QuickViewStore.stage] exactly like Open-With, so marks, position and "Continue from device" work the same.
 */
@HiltViewModel
class PhoneFolderViewModel @Inject constructor(
    private val store: PhoneFolderStore,
    private val quick: QuickViewStore,
) : ViewModel() {
    private val state = MutableStateFlow(PhoneUi())
    val ui: StateFlow<PhoneUi> = state.asStateFlow()
    private var kind = RecentKind.PDF
    private var loading: Job? = null

    /** Called each time the dialog opens: loads the folders and shows the last one's files. */
    fun start(forKind: RecentKind) {
        kind = forKind
        viewModelScope.launch {
            val folders = store.folders.first()
            val last = store.last.first()?.takeIf { l -> folders.any { it.uri == l } } ?: folders.lastOrNull()?.uri
            state.value = PhoneUi(folders = folders, pickerStart = store.pickerStart(last))
            if (last != null) show(last)
        }
    }

    fun choose(uri: String) {
        viewModelScope.launch {
            store.select(uri)
            show(uri)
        }
    }

    fun addFolder(tree: Uri) {
        viewModelScope.launch {
            if (!store.add(tree)) {
                state.update { it.copy(message = PhoneMessage.TooManyFolders) }
                return@launch
            }
            state.update { it.copy(folders = store.folders.first(), message = null) }
            show(tree.toString())
        }
    }

    fun removeFolder(uri: String) {
        viewModelScope.launch {
            store.remove(uri)
            val folders = store.folders.first()
            val next = store.last.first()
            state.update {
                it.copy(
                    folders = folders,
                    message = null,
                    selected = null,
                    path = emptyList(),
                    files = PhoneFiles.NoFolder,
                )
            }
            if (next != null) show(next)
        }
    }

    /** Opens [file] like Open-With; [onOpen] gets the Reader id. */
    fun open(file: PhoneFile, onOpen: (String) -> Unit) {
        if (state.value.opening) return
        state.update { it.copy(opening = true, message = null) }
        viewModelScope.launch {
            val staged = quick.stage(file.uri)
            state.update { it.copy(opening = false) }
            when (staged) {
                is QuickStage.Temp -> onOpen(staged.token)
                is QuickStage.Library -> onOpen(staged.documentId)
                QuickStage.NotPdf, QuickStage.Failed -> state.update { it.copy(message = PhoneMessage.OpenFailed) }
            }
        }
    }

    /** Goes into the sub-folder [dir]. */
    fun enter(dir: PhoneDir) {
        val uri = state.value.selected ?: return
        load(uri, state.value.path + dir)
    }

    /** One step up; false = already at the top (nothing done). */
    fun up(): Boolean {
        val uri = state.value.selected ?: return false
        val path = state.value.path
        if (path.isEmpty()) return false
        load(uri, path.dropLast(1))
        return true
    }

    private fun show(uri: String) {
        state.update { it.copy(pickerStart = store.pickerStart(uri)) }
        load(uri, emptyList())
    }

    private fun load(uri: String, path: List<PhoneDir>) {
        loading?.cancel()
        state.update { it.copy(selected = uri, path = path, files = PhoneFiles.Loading) }
        loading = viewModelScope.launch {
            val listing = store.list(uri, kind, path.lastOrNull()?.docId)
            val files = when (listing) {
                is PhoneListing.Ready -> PhoneFiles.Ready(listing.files, listing.dirs)
                PhoneListing.Unavailable -> PhoneFiles.Unavailable
            }
            state.update { it.copy(files = files) }
        }
    }
}
