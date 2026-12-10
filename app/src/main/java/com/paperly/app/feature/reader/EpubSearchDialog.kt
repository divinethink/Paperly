package com.paperly.app.feature.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paperly.app.R
import org.readium.r2.navigator.Decoration

private const val SEARCH_GROUP = "search"
private val HitColor = Color(0x66FFEB3B) // translucent yellow, same as the PDF search
private val CurrentHitColor = Color(0x99FF9800) // the hit shown now: stronger orange

/**
 * In-book search (like a browser's find bar): every hit is highlighted in the book itself, Prev / Next move
 * through them. Closing the bar takes the highlights away; nothing is saved.
 */
@Composable
internal fun EpubSearchEntry(viewModel: EpubReaderViewModel, onClose: () -> Unit) {
    val state by viewModel.searchState.collectAsStateWithLifecycle()
    EpubSearchBar(
        state = state,
        onSearch = viewModel::search,
        onStep = viewModel::stepSearch,
        onClose = {
            viewModel.closeSearch()
            onClose()
        },
    )
}

/**
 * Draws all hits in the book and moves to the current one on every Prev / Next / new search. Always composed, so a
 * closed search (empty state) also clears the highlights.
 */
@Composable
internal fun EpubSearchHighlights(viewModel: EpubReaderViewModel, darkPage: Boolean) {
    val state by viewModel.searchState.collectAsStateWithLifecycle()
    val activity = LocalContext.current as FragmentActivity
    val kind = if (darkPage) EpubLineKind.HIGHLIGHT_PLAIN else EpubLineKind.HIGHLIGHT
    LaunchedEffect(state.hits, state.index, darkPage) {
        val decorations = state.hits.mapIndexed { i, hit ->
            val tint = if (i == state.index) CurrentHitColor else HitColor
            Decoration(id = "hit$i", locator = hit.locator, style = EpubLineStyle(kind, tint.toArgb(), 0f))
        }
        EpubFragmentHost.awaitNavigator(activity).applyDecorations(decorations, SEARCH_GROUP)
    }
    LaunchedEffect(state.jump) {
        val hit = state.current ?: return@LaunchedEffect
        EpubFragmentHost.awaitNavigator(activity).go(hit.locator, animated = false)
    }
}

@Composable
private fun EpubSearchBar(
    state: EpubSearchState,
    onSearch: (String) -> Unit,
    onStep: (Int) -> Unit,
    onClose: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf(state.query) }
    val keyboard = LocalSoftwareKeyboardController.current
    val submit = {
        keyboard?.hide() // so the found line is not hidden behind the keyboard
        onSearch(query)
    }
    Column(Modifier.fillMaxWidth().background(barColor()).padding(horizontal = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                label = { Text(stringResource(R.string.epub_search_hint)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { submit() }),
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.epub_close))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(searchStatus(state), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            val enabled = state.hits.isNotEmpty()
            TextButton(onClick = { onStep(-1) }, enabled = enabled) {
                Text(stringResource(R.string.reader_search_prev))
            }
            TextButton(onClick = { onStep(1) }, enabled = enabled) {
                Text(stringResource(R.string.reader_search_next))
            }
        }
    }
}

@Composable
private fun searchStatus(state: EpubSearchState): String = when {
    state.searching -> stringResource(R.string.epub_searching)
    state.searched && state.hits.isEmpty() -> stringResource(R.string.epub_search_empty)
    state.hits.isNotEmpty() -> {
        // the search stops at MAX_HITS; "100+" says there may be more
        val total = if (state.hits.size >= MAX_HITS) "${state.hits.size}+" else "${state.hits.size}"
        stringResource(R.string.epub_search_count, state.index + 1, total)
    }
    else -> ""
}
