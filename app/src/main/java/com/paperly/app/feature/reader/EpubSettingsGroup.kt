package com.paperly.app.feature.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private const val CARD_RADIUS = 20
private const val BADGE_SIZE = 48

/** A settings card that starts closed: a preview letter in the chosen [font], the title and the current values. */
@Composable
internal fun CollapsibleGroup(
    title: Int,
    summary: String,
    font: FontFamily,
    content: @Composable ColumnScope.() -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val label = stringResource(title)
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        shape = RoundedCornerShape(CARD_RADIUS.dp),
        color = colors.surfaceContainerHigh,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Row(
            Modifier.clickable(role = Role.Button, onClickLabel = label) { open = !open }.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FontBadge(font)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(summary, style = MaterialTheme.typography.bodyMedium, color = colors.primary)
            }
            Icon(
                if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
            )
        }
    }
    AnimatedVisibility(open) { Column(content = content) }
}

@Composable
private fun FontBadge(font: FontFamily) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.size(BADGE_SIZE.dp).background(colors.primaryContainer, CircleShape).clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "অ",
            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = font),
            color = colors.onPrimaryContainer,
        )
    }
}
