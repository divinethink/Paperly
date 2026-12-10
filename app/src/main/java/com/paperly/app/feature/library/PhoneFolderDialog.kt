package com.paperly.app.feature.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paperly.app.R
import com.paperly.app.core.file.RecentKind
import com.paperly.app.data.phone.PhoneFile
import com.paperly.app.data.phone.PhoneFolder
import com.paperly.app.domain.document.LibraryType

/** The file kind a Library tab can open from the phone; the Scanned tab has none. */
internal fun LibraryType.phoneKind(): RecentKind? = when (this) {
    LibraryType.PDF -> RecentKind.PDF
    LibraryType.EPUB -> RecentKind.EPUB
    LibraryType.SCAN -> null
}

/**
 * "Open from phone": a full-screen page. Pick a folder once (the app remembers it), then tap a PDF/EPUB in it to read
 * it without importing. [onOpenReader] gets the Reader id of the opened file.
 */
@Composable
internal fun PhoneFolderDialog(kind: RecentKind, onOpenReader: (String) -> Unit, onDismiss: () -> Unit) {
    val viewModel: PhoneFolderViewModel = hiltViewModel()
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    LaunchedEffect(kind) { viewModel.start(kind) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) viewModel.addFolder(tree)
    }
    Dialog(
        onDismissRequest = { if (!viewModel.up()) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize()) {
                PhoneTopBar(onDismiss)
                Box(Modifier.weight(1f)) {
                    PhoneBody(ui, kind, viewModel) { file ->
                        viewModel.open(file) { id ->
                            onDismiss()
                            onOpenReader(id)
                        }
                    }
                }
                FilledTonalButton(
                    onClick = { picker.launch(ui.pickerStart) },
                    enabled = ui.canAdd,
                    modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 56.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.phone_add_folder), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun PhoneTopBar(onClose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.phone_close))
        }
        Text(stringResource(R.string.phone_open_title), style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun PhoneBody(ui: PhoneUi, kind: RecentKind, viewModel: PhoneFolderViewModel, onOpen: (PhoneFile) -> Unit) {
    var showFolders by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<PhoneFolder?>(null) }
    removing?.let { folder ->
        RemoveFolderDialog(
            folder,
            onConfirm = {
                viewModel.removeFolder(folder.uri)
                removing = null
            },
            onCancel = { removing = null },
        )
    }
    Column(Modifier.fillMaxSize()) {
        ui.message?.let {
            Text(
                stringResource(it.res),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        val current = ui.folders.firstOrNull { it.uri == ui.selected }
        when {
            ui.folders.isEmpty() -> Note(R.string.phone_no_folder)
            showFolders || current == null -> FolderList(
                folders = ui.folders,
                selected = ui.selected,
                onChoose = {
                    viewModel.choose(it)
                    showFolders = false
                },
                onRemove = { removing = it },
            )
            else -> {
                CurrentFolderCard(current, onChange = { showFolders = true })
                FileArea(ui, kind, viewModel, onOpen)
            }
        }
    }
}

@Composable
private fun FileArea(ui: PhoneUi, kind: RecentKind, viewModel: PhoneFolderViewModel, onOpen: (PhoneFile) -> Unit) {
    when (val files = ui.files) {
        PhoneFiles.NoFolder -> Unit
        PhoneFiles.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        PhoneFiles.Unavailable -> Note(R.string.phone_folder_gone)
        is PhoneFiles.Ready ->
            if (files.files.isEmpty() && files.dirs.isEmpty() && ui.path.isEmpty()) {
                Note(kind.emptyRes())
            } else {
                FileList(files, ui, viewModel::enter, viewModel::up, onOpen)
            }
    }
}

@StringRes
private fun RecentKind.emptyRes(): Int = when (this) {
    RecentKind.PDF -> R.string.phone_empty_pdf
    RecentKind.EPUB -> R.string.phone_empty_epub
}

@Composable
private fun Note(@StringRes res: Int) {
    Text(
        stringResource(res),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
    )
}
