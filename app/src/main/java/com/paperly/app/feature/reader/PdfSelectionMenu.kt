package com.paperly.app.feature.reader

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalDensity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paperly.app.domain.reader.AnnotationType

/**
 * Both floating menus of the page area, placed next to what they act on with the same rule ([popupPlacement]):
 * the text-selection menu ([PdfSelectionPopup]), the quick-box menu for scan pages ([PdfQuickMenu]) and the menu
 * of a picked saved mark ([PdfMarkEditMenu]).
 */
@Composable
internal fun PdfSelectionMenu(
    viewModel: ReaderViewModel,
    port: SelectionViewport,
    onEditor: (AnnotationEditor) -> Unit,
) {
    val scanPages: ScanPageViewModel = hiltViewModel()
    val isScan by scanPages.isScan.collectAsStateWithLifecycle()
    val search by viewModel.search.state.collectAsStateWithLifecycle()
    val types = pdfMarkTypes(boxAllowed(isScan, search.probed, search.available))
    PdfSelectionPopup(viewModel, port, onEditor, types)
    PdfQuickMenu(viewModel, port, onEditor, types)
    PdfMarkEditMenu(viewModel, port, onEditor, types)
}

/** The area the menus may use: below the top bar and above the navigation bar. */
@Composable
internal fun selectionPort(
    listState: LazyListState,
    zoom: PageZoomState,
    basePx: Float,
    viewportPx: Float,
    heightPx: Float,
): SelectionViewport {
    val density = LocalDensity.current
    val edge = readerEdgePadding()
    return with(density) {
        SelectionViewport(
            listState,
            zoom,
            basePx,
            viewportPx,
            heightPx - edge.calculateBottomPadding().toPx(),
            topPx = edge.calculateTopPadding().toPx(),
        )
    }
}

/** Box is for scans: an app scan, or a PDF whose sampled pages have no readable text. */
internal fun boxAllowed(isScan: Boolean, probed: Boolean, readableText: Boolean): Boolean =
    isScan || (probed && !readableText)

internal fun pdfMarkTypes(box: Boolean): List<AnnotationType> = if (box) PDF_MARK_TYPES else MARK_TYPES
