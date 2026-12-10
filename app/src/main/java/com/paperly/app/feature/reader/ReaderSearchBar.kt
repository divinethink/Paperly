package com.paperly.app.feature.reader

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.paperly.app.R

@Composable
internal fun SearchBar(controller: ReaderSearchController, state: SearchUiState) {
    val keyboard = LocalSoftwareKeyboardController.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        OutlinedTextField(
            value = state.query,
            onValueChange = controller::onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text(stringResource(R.string.reader_search_hint)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    keyboard?.hide() // so the found line is not hidden behind the keyboard
                    controller.submit()
                },
            ),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(searchStatus(state), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            TextButton(onClick = controller::previous, enabled = state.matches.isNotEmpty()) {
                Text(stringResource(R.string.reader_search_prev))
            }
            TextButton(onClick = controller::next, enabled = state.matches.isNotEmpty()) {
                Text(stringResource(R.string.reader_search_next))
            }
        }
        if (state.partialMatch) {
            Text(stringResource(R.string.reader_search_partial), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun searchStatus(state: SearchUiState): String = when {
    state.searching -> stringResource(R.string.reader_search_searching)
    state.failed -> stringResource(R.string.reader_search_failed)
    state.submitted && state.matches.isEmpty() -> stringResource(R.string.reader_search_none)
    state.matches.isNotEmpty() ->
        stringResource(R.string.reader_search_count, state.index + 1, state.matches.size)
    else -> ""
}

internal val SEARCH_BARS_HEIGHT = 220.dp // status bar + top bar + search box + Prev/Next row, roughly
private const val MATCH_SPOT = 3 // the match lands a third of the way down the screen part below the bars

/** Brings [jump]'s page in, then moves the match itself below the search bars (not under them, not off-screen). */
internal suspend fun LazyListState.scrollToMatch(jump: SearchJump, barsPx: Float) {
    animateScrollToItem(jump.page)
    val item = layoutInfo.visibleItemsInfo.firstOrNull { it.index == jump.page } ?: return
    val target = jump.rect?.let { barsPx + (layoutInfo.viewportSize.height - barsPx) / MATCH_SPOT } ?: barsPx
    val y = item.offset + (jump.rect?.top ?: 0f) * item.size
    animateScrollBy(y - target)
}
