package com.paperly.app.feature.scanner

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.paperly.app.R
import com.paperly.app.domain.scanner.BatchColor
import com.paperly.app.domain.scanner.SCAN_FILTER_CHOICES
import com.paperly.app.domain.scanner.ScanFilter

/**
 * Shown once for a fresh multi-page scan (gallery picks or multi-page camera), Notebloc style: Border adjustment
 * (on = crop each page next, off = save the whole pictures now), Filter (default Paperly) and Color (default Color)
 * for every page. Cancel keeps those defaults; each page can still be changed later.
 */
@Composable
internal fun ScanBatchDialog(onApply: (ScanFilter, BatchColor, Boolean) -> Unit, onSkip: () -> Unit) {
    var border by remember { mutableStateOf(true) }
    var filter by remember { mutableStateOf(ScanFilter.PAPERLY) }
    var color by remember { mutableStateOf(BatchColor.COLOR) }
    AlertDialog(
        onDismissRequest = onSkip,
        title = { Text(stringResource(R.string.scan_batch_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BorderRow(border) { border = it }
                ChoiceMenu(
                    label = stringResource(R.string.scan_batch_filter),
                    current = stringResource(filterLabel(filter)),
                    options = SCAN_FILTER_CHOICES.map { it to stringResource(filterLabel(it)) },
                ) { filter = it }
                ChoiceMenu(
                    label = stringResource(R.string.scan_batch_color),
                    current = stringResource(colorLabel(color)),
                    options = BatchColor.entries.map { it to stringResource(colorLabel(it)) },
                ) { color = it }
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(filter, color, border) }) {
                Text(stringResource(R.string.scan_batch_apply))
            }
        },
        dismissButton = { TextButton(onClick = onSkip) { Text(stringResource(android.R.string.cancel)) } },
    )
}

private fun colorLabel(color: BatchColor): Int = when (color) {
    BatchColor.COLOR -> R.string.scan_filter_color
    BatchColor.GRAY -> R.string.scan_filter_gray
    BatchColor.BW -> R.string.scan_batch_bw
}

@Composable
private fun BorderRow(checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .toggleable(checked, role = Role.Checkbox, onValueChange = onChange)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.scan_batch_border), style = MaterialTheme.typography.bodyLarge)
        Checkbox(checked = checked, onCheckedChange = null)
    }
}

/** "Label  [value ▾]": tapping the value opens the list. */
@Composable
private fun <T> ChoiceMenu(label: String, current: String, options: List<Pair<T, String>>, onPick: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Box {
            Row(
                Modifier
                    .clickable(role = Role.DropdownList) { open = true }
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(current, style = MaterialTheme.typography.bodyLarge)
                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEach { (value, name) ->
                    DropdownMenuItem(
                        text = { Text(name) },
                        onClick = {
                            onPick(value)
                            open = false
                        },
                    )
                }
            }
        }
    }
}
