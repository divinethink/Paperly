package com.paperly.app.feature.reader

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paperly.app.R
import com.paperly.app.core.ui.icons.FitHeightGlyph
import com.paperly.app.core.ui.icons.FitWidthGlyph
import com.paperly.app.core.ui.icons.RedoGlyph
import com.paperly.app.core.ui.icons.ReflowGlyph
import com.paperly.app.core.ui.icons.UndoGlyph
import com.paperly.app.domain.reader.ReaderTheme
import com.paperly.app.feature.scanner.LocalOpenScanEditor
import kotlinx.coroutines.launch

private const val MENU_RADIUS = 24
private const val SEARCH_SLOT_DP = 48
private const val UNMARKED_ALPHA = 0.6f
private const val SCAN_BAR_BUTTON_DP = 40 // slimmer buttons on the scan bar so the page name has room

/** What the top bar needs to flip Fit-width / Fit-height. */
internal class FitToggle(val fitHeight: Boolean, val onToggle: () -> Unit)

/** PDF Reader top bar: Back, search (when the text layer is readable) and, once pages exist, the actions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReaderTopBar(viewModel: ReaderViewModel, listState: LazyListState, fit: FitToggle, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val search by viewModel.search.state.collectAsStateWithLifecycle()
    val scanPages: ScanPageViewModel = hiltViewModel()
    val isScan by scanPages.isScan.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var goToPage by remember { mutableStateOf(false) }
    if (goToPage) {
        GoToPageDialog(
            pageCount = state.pageCount,
            onGo = { page ->
                goToPage = false
                scope.launch { listState.scrollToItem(page - 1) }
            },
            onDismiss = { goToPage = false },
        )
    }
    val buttonSize = if (isScan) SCAN_BAR_BUTTON_DP.dp else LocalMinimumInteractiveComponentSize.current
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides buttonSize) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.reader_back))
            }
            if (isScan && state.pageCount > 0) {
                ScanTitleAndTools(scanPages, listState.firstVisibleItemIndex)
            } else {
                ReaderBarTitle(state.document?.title.orEmpty())
            }
            SearchSlot(viewModel, search, buttonSize)
            if (state.pageCount > 0) {
                val page = listState.firstVisibleItemIndex
                ReaderActions(viewModel, page, fit.fitHeight, fit.onToggle) { goToPage = true }
            }
        }
    }
}

/** Search icon; until the pages are sampled its place stays empty, so the icons on the right do not jump. */
@Composable
private fun SearchSlot(viewModel: ReaderViewModel, search: SearchUiState, buttonSize: Dp) {
    if (search.available) {
        IconButton(onClick = viewModel.search::toggle) {
            Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.reader_search))
        }
    } else if (!search.probed) {
        Spacer(Modifier.size(minOf(buttonSize, SEARCH_SLOT_DP.dp)))
    }
}

/** File name between Back and the actions: one line, "…" when long; blank title keeps the empty slot. */
@Composable
internal fun RowScope.ReaderBarTitle(title: String) {
    if (title.isBlank()) {
        Spacer(Modifier.weight(1f))
        return
    }
    Text(
        title,
        Modifier.weight(1f).padding(horizontal = 4.dp),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Reader top-bar actions: Bookmark, Annotate toggle, ⚙ (Theme + Comfort), ⋮ menu (Fit, Reflow, file actions). */
@Composable
fun ReaderActions(
    viewModel: ReaderViewModel,
    page: Int,
    fitHeight: Boolean,
    onToggleFit: () -> Unit,
    onGoToPage: () -> Unit,
) {
    BookmarkAndAnnotate(viewModel, page)
    var showComfort by remember { mutableStateOf(false) }
    if (showComfort) {
        val theme by viewModel.theme.collectAsStateWithLifecycle()
        ComfortSheet(theme, viewModel::setTheme) { showComfort = false }
    }
    IconButton(onClick = { showComfort = true }) {
        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.reader_display_settings))
    }
    OverflowMenu(viewModel, page, fitHeight, onToggleFit, onGoToPage)
}

@Composable
private fun BookmarkAndAnnotate(viewModel: ReaderViewModel, page: Int) {
    val bookmarks by viewModel.bookmarkedPages.collectAsStateWithLifecycle()
    val bookmarked = page in bookmarks
    IconButton(onClick = { viewModel.toggleBookmark(page) }) {
        Icon(
            Icons.Filled.Star,
            contentDescription = stringResource(
                if (bookmarked) R.string.reader_bookmark_remove else R.string.reader_bookmark_add,
            ),
            tint = if (bookmarked) {
                MaterialTheme.colorScheme.primary
            } else {
                LocalContentColor.current.copy(alpha = UNMARKED_ALPHA)
            },
        )
    }
    val annotate by viewModel.annotations.annotateMode.collectAsStateWithLifecycle()
    IconToggleButton(
        checked = annotate,
        onCheckedChange = { viewModel.annotations.toggleMode() },
        colors = IconButtonDefaults.iconToggleButtonColors(
            checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.reader_annotate_mode))
    }
    val canUndo by viewModel.annotations.canUndo.collectAsStateWithLifecycle()
    if (canUndo) {
        IconButton(onClick = viewModel.annotations::undo) {
            Icon(UndoGlyph, contentDescription = stringResource(R.string.reader_undo))
        }
    }
}

@Composable
private fun OverflowMenu(
    viewModel: ReaderViewModel,
    page: Int,
    fitHeight: Boolean,
    onToggleFit: () -> Unit,
    onGoToPage: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }) {
        Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.reader_more))
    }
    val search by viewModel.search.state.collectAsStateWithLifecycle()
    val reflow by viewModel.reflow.collectAsStateWithLifecycle()
    val scanPages: ScanPageViewModel = hiltViewModel()
    val isScan by scanPages.isScan.collectAsStateWithLifecycle()
    val canEditPages by scanPages.canEditPages.collectAsStateWithLifecycle()
    var editingPage by remember { mutableStateOf(false) }
    val files = rememberReaderFileActions(viewModel) // outside the dropdown: its launcher must outlive the menu
    val copyScanText = rememberCopyScanText(scanPages)
    if (editingPage) ScanPageEditor(page, scanPages) { editingPage = false }
    DropdownMenu(
        expanded = open,
        onDismissRequest = { open = false },
        shape = RoundedCornerShape(MENU_RADIUS.dp),
        containerColor = MaterialTheme.colorScheme.surfaceBright,
    ) {
        RedoMenuItem(viewModel) { open = false }
        if (!reflow) GoToPageMenuItem(onGoToPage) { open = false }
        // Readable text layers use the text; scans/Bengali/broken text layers are read by OCR (P10). Once sampled.
        if (search.probed) {
            MenuRow(if (reflow) R.string.reader_view_original else R.string.reader_view_reflow, ReflowGlyph) {
                viewModel.toggleReflow()
                open = false
            }
        }
        MenuRow(
            if (fitHeight) R.string.reader_fit_width else R.string.reader_fit_height,
            if (fitHeight) FitWidthGlyph else FitHeightGlyph,
        ) {
            onToggleFit()
            open = false
        }
        if (isScan) {
            ScanMenuItems(onPageNote = { editingPage = true }, onCopyText = copyScanText) { open = false }
        }
        if (canEditPages) EditPagesMenuItem(scanPages.documentId) { open = false }
        MenuDivider()
        files?.let { FileMenuItems(it) { open = false } }
        SharePdfAnnotationsItem(viewModel) { open = false }
        SelectLogMenuItem { open = false }
    }
}

/** Opens the page-number dialog (the page list is hidden in Reflow, so the caller leaves this out there). */
@Composable
private fun GoToPageMenuItem(onGoToPage: () -> Unit, onDone: () -> Unit) {
    MenuRow(R.string.reader_go_to_page, Icons.AutoMirrored.Filled.ArrowForward) {
        onGoToPage()
        onDone()
    }
}

/** Does again what Undo took back; only shown after an Undo. */
@Composable
private fun RedoMenuItem(viewModel: ReaderViewModel, onDone: () -> Unit) {
    val canRedo by viewModel.annotations.canRedo.collectAsStateWithLifecycle()
    if (!canRedo) return
    MenuRow(R.string.reader_redo, RedoGlyph) {
        viewModel.annotations.redo()
        onDone()
    }
}

/** S2: opens the scan page editor (navigation pops the Reader first: the editor replaces the file). */
@Composable
private fun EditPagesMenuItem(documentId: String, onDone: () -> Unit) {
    val openEditor = LocalOpenScanEditor.current
    MenuRow(R.string.scan_edit_pages, null) {
        onDone()
        openEditor(documentId)
    }
}

internal fun themeName(theme: ReaderTheme): Int = when (theme) {
    ReaderTheme.AUTO -> R.string.reader_theme_auto
    ReaderTheme.LIGHT -> R.string.reader_theme_light
    ReaderTheme.SEPIA -> R.string.reader_theme_sepia
    ReaderTheme.WARM -> R.string.reader_theme_warm
    ReaderTheme.DARK -> R.string.reader_theme_dark
    ReaderTheme.AMOLED -> R.string.reader_theme_amoled
}
