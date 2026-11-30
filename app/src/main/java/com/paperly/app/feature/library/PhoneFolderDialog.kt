package com.paperly.app.feature.library

import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paperly.app.R
import com.paperly.app.core.file.RecentKind
import com.paperly.app.data.phone.PhoneFile
import com.paperly.app.domain.document.LibraryType
import java.text.DateFormat
import java.util.Date

/** The file kind a Library tab can open from the phone; the Scanned tab has none. */
internal fun LibraryType.phoneKind(): RecentKind? = when (this) {
    LibraryType.PDF -> RecentKind.PDF
    LibraryType.EPUB -> RecentKind.EPUB
    LibraryType.SCAN -> null
}

/**
 * "Open from phone": pick a folder once (the app remembers it), then tap a PDF/EPUB in it to read it without
 * importing. [onOpenReader] gets the Reader id of the opened file.
 */
@Composable
internal fun PhoneFolderDialog(kind: RecentKind, onOpenReader: (String) -> Unit, onDismiss: () -> Unit) {
    val viewModel: PhoneFolderViewModel = hiltViewModel()
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    LaunchedEffect(kind) { viewModel.start(kind) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) viewModel.addFolder(tree)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.phone_open_title)) },
        text = {
            PhoneDialogBody(ui, kind, viewModel) { file ->
                viewModel.open(file) { id ->
                    onDismiss()
                    onOpenReader(id)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { picker.launch(ui.pickerStart) }, enabled = ui.canAdd) {
                Text(stringResource(R.string.phone_add_folder))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.phone_close)) } },
    )
}

@Composable
private fun PhoneDialogBody(
    ui: PhoneUi,
    kind: RecentKind,
    viewModel: PhoneFolderViewModel,
    onOpen: (PhoneFile) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (ui.folders.isNotEmpty()) FolderChips(ui, viewModel)
        ui.message?.let { Text(stringResource(it.res), color = MaterialTheme.colorScheme.error) }
        when (val files = ui.files) {
            PhoneFiles.NoFolder -> Note(R.string.phone_no_folder)
            PhoneFiles.Loading -> CircularProgressIndicator()
            PhoneFiles.Unavailable -> Note(R.string.phone_folder_gone)
            is PhoneFiles.Ready ->
                if (files.files.isEmpty()) Note(kind.emptyRes()) else FileList(files.files, ui.opening, onOpen)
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
    Text(stringResource(res), style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun FolderChips(ui: PhoneUi, viewModel: PhoneFolderViewModel) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(ui.folders, key = { it.uri }) { folder ->
            FilterChip(
                selected = folder.uri == ui.selected,
                onClick = { viewModel.choose(folder.uri) },
                label = { Text(folder.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        }
    }
    ui.selected?.let { selected ->
        TextButton(onClick = { viewModel.removeFolder(selected) }) {
            Text(stringResource(R.string.phone_remove_folder))
        }
    }
}

@Composable
private fun FileList(files: List<PhoneFile>, opening: Boolean, onOpen: (PhoneFile) -> Unit) {
    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
        items(files, key = { it.uri }) { file ->
            Column(
                Modifier.fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(enabled = !opening) { onOpen(file) }
                    .padding(vertical = 8.dp),
            ) {
                Text(
                    file.name,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    fileDetail(file),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun fileDetail(file: PhoneFile): String {
    val size = Formatter.formatShortFileSize(LocalContext.current, file.size)
    if (file.modified <= 0L) return size
    return size + " · " + DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(file.modified))
}
