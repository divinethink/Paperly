package com.paperly.app.feature.reader

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.paperly.app.R
import com.paperly.app.domain.reader.AnnotateStyle
import com.paperly.app.domain.reader.AnnotationStroke
import com.paperly.app.domain.reader.AnnotationType
import com.paperly.app.domain.reader.lookFor

private val PanelPadding = 12.dp
private val PanelBottom = 8.dp
private val PanelGap = 4.dp
private val BarSide = 4.dp
private val DividerGap = 2.dp
private val DividerHeight = 24.dp
private val ActionHeight = 42.dp // as tall as the icon buttons
private val ActionPadding = 8.dp

/** Each tool's remembered look and the tool the bar starts on. */
internal class ToolLooks(
    val current: AnnotationType,
    private val tools: Map<AnnotationType, AnnotateStyle>,
) {
    fun of(type: AnnotationType): AnnotateStyle = tools.lookFor(type)
}

/**
 * The bar (colour dot | mark icons | Note | Copy) and, under the dot, the panel: first the tool, then its colour and
 * thickness (or highlight strength), so a colour always goes to the tool the user means. The panel opens on the side
 * of the bar away from the text ([FloatingToolbar]). [place] puts the bar next to what it acts on.
 */
@Composable
internal fun SelectionToolbar(
    looks: ToolLooks,
    marked: AnnotationType?,
    actions: SelectionActions,
    place: (bar: IntSize, area: IntSize) -> BarPlacement,
) {
    var panel by remember { mutableStateOf(false) } // opened by the colour dot
    var picked by remember(marked) { mutableStateOf<AnnotationType?>(null) } // tool chosen inside the panel
    val tool = picked ?: marked?.takeIf { it in actions.types }
        ?: looks.current.takeIf { it in actions.types } ?: AnnotationType.HIGHLIGHT
    FloatingToolbar(
        panelOpen = panel,
        place = place,
        panel = { SelectionPanel(looks, tool, actions) { picked = it } },
        bar = {
            Row(Modifier.padding(horizontal = BarSide), verticalAlignment = Alignment.CenterVertically) {
                ColorDot(looks.of(tool).color, panel) { panel = !panel }
                BarDivider()
                MarkIconRow(marked, { looks.of(it).color }, types = actions.types, onPick = actions.onMark)
                BarDivider()
                TextAction(R.string.reader_annotation_note) { actions.onMark(AnnotationType.NOTE) }
                BarDivider()
                TextAction(actions.lastLabel, actions.onCopy)
            }
        },
    )
}

@Composable
private fun SelectionPanel(
    looks: ToolLooks,
    tool: AnnotationType,
    actions: SelectionActions,
    onTool: (AnnotationType) -> Unit,
) {
    val strength: HighlightStrengthViewModel = hiltViewModel()
    val style = looks.of(tool)
    val rowShape = Modifier
        .fillMaxWidth()
        .padding(horizontal = PanelPadding)
        .clip(RoundedCornerShape(12.dp))
        .background(MaterialTheme.colorScheme.surfaceVariant)
    Column(Modifier.padding(bottom = PanelBottom)) {
        MarkIconRow(
            tool,
            { looks.of(it).color },
            Modifier.fillMaxWidth().padding(top = PanelGap),
            actions.types,
            onTool,
        )
        ColorRow(style.color, Modifier.fillMaxWidth().padding(vertical = PanelGap)) { actions.onColor(tool, it) }
        // a highlight has a strength, a line has a thickness
        if (AnnotationStroke.appliesTo(tool)) {
            StrokeRow(style.stroke, style.color, rowShape) { actions.onStroke(tool, it) }
        } else {
            StrengthRow(HighlightLook.strength, style.color, rowShape, strength::set)
        }
    }
}

/** Text button as tight as the icons (a Material TextButton is at least 58 dp wide, which spread Note and Copy). */
@Composable
private fun TextAction(
    @StringRes label: Int,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .height(ActionHeight)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = ActionPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** Thin separator between the groups of the bar (colour | marks | Note, Copy). */
@Composable
private fun BarDivider() {
    Box(
        Modifier
            .padding(horizontal = DividerGap)
            .width(1.dp)
            .height(DividerHeight)
            .background(MaterialTheme.colorScheme.outlineVariant),
    )
}
