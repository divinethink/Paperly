package com.paperly.app.feature.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperly.app.R
import com.paperly.app.core.ui.icons.ChevronGlyph
import com.paperly.app.core.ui.icons.FolderGlyph
import com.paperly.app.domain.folder.Folder

/** Folder actions of the Library screen, grouped so the composables stay under the parameter-count limit. */
internal class FolderUi(
    val onSelect: (String?) -> Unit,
    val onNew: () -> Unit,
    val onRename: () -> Unit,
    val onDelete: (withDocuments: Boolean) -> Unit,
)

/** Library list callbacks (import, scan, retry, open a folder), grouped for the same reason. */
internal class ListActions(
    val onImport: (ImportKind) -> Unit,
    val onScan: () -> Unit,
    val onRetry: () -> Unit,
    val onOpenFolder: (String) -> Unit,
)

internal fun LibraryUiState.openFolder(): Folder? = folders.firstOrNull { it.id == selectedFolderId }

/** The folder one level up from the open one (null = top level). Back on the Scanned tab goes here. */
internal fun LibraryUiState.parentFolderId(): String? = folderPath.getOrNull(folderPath.size - 2)?.id

/** One folder in the Scanned list: brown icon tile, name, "N documents" and a chevron (clearly not a document). */
@Composable
internal fun ScanFolderRow(item: ScanFolderItem, onOpen: (String) -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.padding(vertical = 3.dp).fillMaxWidth().clickable(role = Role.Button) { onOpen(item.id) },
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        FolderGlyph,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    item.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    pluralStringResource(R.plurals.scan_folder_documents, item.count, item.count),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Icon(
                ChevronGlyph,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

/** One folder as a small grid tile (same height as a cover): icon, name and "N documents". Used in Grid view. */
@Composable
internal fun ScanFolderCell(item: ScanFolderItem, height: Dp, onOpen: (String) -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth().height(height).clickable(role = Role.Button) { onOpen(item.id) },
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                FolderGlyph,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp),
            )
            Text(
                item.name,
                style = MaterialTheme.typography.labelMedium,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                pluralStringResource(R.plurals.scan_folder_documents, item.count, item.count),
                style = MaterialTheme.typography.labelSmall,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private val ChipNameMaxWidth = 130.dp

/** Grid views: all folders in one slim row that scrolls sideways, so the documents start higher up the screen. */
@Composable
internal fun ScanFolderChips(folders: List<ScanFolderItem>, onOpen: (String) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        items(folders, key = { it.id }) { folder -> ScanFolderChip(folder, onOpen) }
    }
}

@Composable
private fun ScanFolderChip(item: ScanFolderItem, onOpen: (String) -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.clickable(role = Role.Button) { onOpen(item.id) },
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                FolderGlyph,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Column {
                Text(
                    item.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = ChipNameMaxWidth),
                )
                Text(
                    pluralStringResource(R.plurals.scan_folder_documents, item.count, item.count),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                )
            }
        }
    }
}
