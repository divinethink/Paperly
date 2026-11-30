package com.paperly.app.feature.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.paperly.app.R
import com.paperly.app.domain.document.LibraryType
import com.paperly.app.domain.folder.FOLDER_PATH_SEPARATOR

/** What the folder header shows and does besides the folder itself, grouped for the parameter-count limit. */
internal class FolderHeaderInfo(
    val title: String,
    val type: LibraryType,
    val isImporting: Boolean,
    val canAddFolder: Boolean,
    val onNewFolder: () -> Unit,
    val onQuery: (String) -> Unit,
)

private const val ENTER_MS = 220
private const val ENTER_RISE_DP = 12

/**
 * The one clean bar shown while a folder is open: Back, the Library title with the folder path under it, then
 * Search, Sort and the menu. Search turns the bar into a search field; Back or the close button leaves it.
 */
@Composable
internal fun FolderHeader(
    state: LibraryUiState,
    info: FolderHeaderInfo,
    ui: FolderUi,
    navigation: LibraryNavigation,
    onImport: (ImportKind) -> Unit,
) {
    var searching by remember { mutableStateOf(state.query.isNotEmpty()) }
    val closeSearch = {
        searching = false
        info.onQuery("")
    }
    BackHandler(enabled = searching, onBack = closeSearch)
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Row(
            Modifier.fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (searching) {
                FolderSearchBar(state.query, info.onQuery, closeSearch)
            } else {
                FolderBar(state, info, ui, navigation, onImport) { searching = true }
            }
        }
    }
}

@Composable
private fun RowScope.FolderSearchBar(
    query: String,
    onQuery: (String) -> Unit,
    onClose: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    IconButton(onClick = onClose) {
        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.folder_back))
    }
    SearchField(query, onQuery, Modifier.weight(1f).focusRequester(focus).padding(end = 12.dp))
}

@Composable
private fun RowScope.FolderBar(
    state: LibraryUiState,
    info: FolderHeaderInfo,
    ui: FolderUi,
    navigation: LibraryNavigation,
    onImport: (ImportKind) -> Unit,
    onSearch: () -> Unit,
) {
    IconButton(onClick = { ui.onSelect(state.parentFolderId()) }) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.folder_back))
    }
    Column(Modifier.weight(1f)) {
        Text(
            info.title,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            state.folderPath.joinToString(FOLDER_PATH_SEPARATOR) { it.name },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    IconButton(onClick = onSearch) {
        Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.search_hint))
    }
    SortButton(state.view, container = Color.Transparent)
    ImportAction(info.type, enabled = !info.isImporting, onImport = onImport)
    FolderMenu(info, ui, navigation)
}

@Composable
private fun FolderMenu(info: FolderHeaderInfo, ui: FolderUi, navigation: LibraryNavigation) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.folder_menu))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (info.canAddFolder) FolderMenuItem(R.string.folder_new, { open = false }, info.onNewFolder)
            FolderMenuItem(R.string.folder_rename, { open = false }, ui.onRename)
            FolderMenuItem(R.string.folder_delete, { open = false }) { ui.onDelete(false) }
            FolderMenuItem(R.string.folder_delete_with_docs, { open = false }) { ui.onDelete(true) }
            LibraryMenuItems(info.type == LibraryType.SCAN, navigation) { open = false }
        }
    }
}

@Composable
private fun FolderMenuItem(label: Int, close: () -> Unit, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        onClick = {
            close()
            onClick()
        },
    )
}

/**
 * A soft fade-and-rise each time the open folder changes, so going in and out of a folder does not snap.
 * Starts transparent for one frame and settles in [ENTER_MS] ms; the list underneath is not touched.
 */
@Composable
internal fun Modifier.folderEnter(folderId: String?): Modifier {
    val progress = remember(folderId) { Animatable(0f) }
    LaunchedEffect(folderId) { progress.animateTo(1f, tween(ENTER_MS)) }
    return graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * ENTER_RISE_DP.dp.toPx()
    }
}
