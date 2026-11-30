package com.paperly.app.feature.library

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.paperly.app.R
import com.paperly.app.domain.document.LibraryView

private val FieldHeight = 48.dp

@StringRes
internal fun LibraryFilter.labelRes(): Int = when (this) {
    LibraryFilter.All -> R.string.filter_all
    LibraryFilter.Favorites -> R.string.filter_favorites
    LibraryFilter.Recent -> R.string.filter_recent
    LibraryFilter.Finished -> R.string.filter_finished
}

/** The active list filter (All / Favorites / Recent / Finished) and how to change it; lives in the sort menu. */
internal class FilterControl(val selected: LibraryFilter, val onSelect: (LibraryFilter) -> Unit)

/** Search field + sort button on one row. */
@Composable
internal fun SearchRow(query: String, onQueryChange: (String) -> Unit, view: LibraryView, filter: FilterControl) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchField(query, onQueryChange, Modifier.weight(1f))
        SortButton(view, filter)
    }
}

@Composable
internal fun SearchField(query: String, onQueryChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val hint = stringResource(R.string.search_hint)
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        modifier = modifier.height(FieldHeight).semantics { contentDescription = hint },
        decorationBox = { inner ->
            Row(
                Modifier.fillMaxWidth().height(FieldHeight).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val muted = MaterialTheme.colorScheme.onSurfaceVariant
                Icon(Icons.Filled.Search, contentDescription = null, tint = muted)
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(hint, style = MaterialTheme.typography.bodyLarge, color = muted)
                    }
                    inner()
                }
            }
        },
    )
}
