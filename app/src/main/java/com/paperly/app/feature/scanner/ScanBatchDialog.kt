package com.paperly.app.feature.scanner

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import com.paperly.app.domain.scanner.SCAN_FILTER_CHOICES
import com.paperly.app.domain.scanner.ScanFilter

/**
 * Shown once for a fresh multi-page scan (gallery picks or multi-page camera): one filter, or black-and-white, for
 * every page. Cancel keeps the default look (Paperly); each page can still be changed later.
 */
@Composable
internal fun ScanBatchDialog(pageCount: Int, onApply: (ScanFilter, Boolean) -> Unit, onSkip: () -> Unit) {
    var filter by remember { mutableStateOf(ScanFilter.PAPERLY) }
    var blackWhite by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onSkip,
        title = { Text(stringResource(R.string.scan_batch_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                Text(stringResource(R.string.scan_batch_body, pageCount), style = MaterialTheme.typography.bodyMedium)
                SCAN_FILTER_CHOICES.forEach { choice ->
                    ChoiceRow(
                        label = stringResource(filterLabel(choice)),
                        selected = !blackWhite && filter == choice,
                    ) {
                        filter = choice
                        blackWhite = false
                    }
                }
                BwRow(blackWhite) { blackWhite = it }
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(filter, blackWhite) }) { Text(stringResource(R.string.scan_batch_apply)) }
        },
        dismissButton = { TextButton(onClick = onSkip) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@Composable
private fun ChoiceRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = onSelect).padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun BwRow(checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox, onValueChange = onChange).padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(
            stringResource(R.string.scan_batch_bw),
            Modifier.padding(start = 12.dp),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}
