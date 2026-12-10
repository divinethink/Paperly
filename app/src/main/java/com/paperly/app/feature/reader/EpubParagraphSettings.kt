package com.paperly.app.feature.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.paperly.app.R
import com.paperly.app.domain.reader.EpubTypography

private const val SWITCH_ROW_MIN_HEIGHT = 48

/** Paragraph gap, first-line indent (steppers; 0 = "Off") and the hyphenation switch. */
@Composable
internal fun ColumnScope.ParagraphSettings(typography: EpubTypography, onTypography: (EpubTypography) -> Unit) {
    SettingsCard(Modifier.padding(top = 8.dp)) {
        StepperRow(R.string.epub_paragraph_spacing, stepText(typography.paragraphSpacing)) {
            onTypography(typography.stepSpacing(it))
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        StepperRow(R.string.epub_paragraph_indent, stepText(typography.paragraphIndent)) {
            onTypography(typography.stepIndent(it))
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        HyphenationRow(typography.hyphenate) { onTypography(typography.copy(hyphenate = it)) }
    }
}

@Composable
private fun stepText(value: Float): String =
    if (value <= 0f) stringResource(R.string.epub_value_off) else "%.2f×".format(value)

@Composable
private fun HyphenationRow(checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = SWITCH_ROW_MIN_HEIGHT.dp)
            .toggleable(checked, role = Role.Switch, onValueChange = onChecked),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.epub_hyphenation), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(R.string.epub_hyphenation_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}
