package com.paperly.app.feature.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.paperly.app.R
import com.paperly.app.core.ui.icons.FolderGlyph
import com.paperly.app.data.phone.PhoneFolder

/** The last part of the folder path ("Files of Hasan/IOM/5th semester" -> "5th semester"). */
internal fun PhoneFolder.shortName(): String = label.trimEnd('/').substringAfterLast('/').ifBlank { label }

@Composable
internal fun RemoveFolderDialog(folder: PhoneFolder, onConfirm: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.phone_remove_title)) },
        text = { Text(stringResource(R.string.phone_remove_body, folder.shortName())) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.phone_remove_confirm)) } },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.phone_cancel)) } },
    )
}

/** The chosen folder, big and plain: its short name, the full path under it and a "Change" word. */
@Composable
internal fun CurrentFolderCard(folder: PhoneFolder, onChange: () -> Unit) {
    Surface(
        onClick = onChange,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(FolderGlyph, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            FolderNames(folder, Modifier.weight(1f))
            Text(
                stringResource(R.string.phone_change_folder),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun FolderNames(folder: PhoneFolder, modifier: Modifier) {
    Column(modifier) {
        Text(
            folder.shortName(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            folder.label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun FolderList(
    folders: List<PhoneFolder>,
    selected: String?,
    onChoose: (String) -> Unit,
    onRemove: (PhoneFolder) -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Text(
                stringResource(R.string.phone_folders_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        items(folders, key = { it.uri }) { folder ->
            FolderRow(folder, folder.uri == selected, { onChoose(folder.uri) }, { onRemove(folder) })
        }
    }
}

@Composable
private fun FolderRow(folder: PhoneFolder, isSelected: Boolean, onChoose: () -> Unit, onRemove: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).clickable(onClick = onChoose).padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(FolderGlyph, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        FolderNames(folder, Modifier.weight(1f))
        if (isSelected) Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.folder_menu))
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.phone_remove_folder)) },
                    onClick = {
                        menu = false
                        onRemove()
                    },
                )
            }
        }
    }
}
