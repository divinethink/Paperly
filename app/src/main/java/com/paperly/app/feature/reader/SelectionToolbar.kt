package com.paperly.app.feature.reader

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
private val ActionSize = 42.dp // as big as the mark icon buttons
private val ActionGlyph = 24.dp

/** Each tool's remembered look and the tool the bar starts on. */
internal class ToolLooks(
    val current: AnnotationType,
    private val tools: Map<AnnotationType, AnnotateStyle>,
) {
    fun of(type: AnnotationType): AnnotateStyle = tools.lookFor(type)
}

/**
 * One bar of icons only (colour dot | mark icons | Note, Copy or Delete). The dot opens a panel with the colour and
 * thickness (or highlight strength) of the tool in use: the picked mark's, else the last one used. No icon appears
 * twice. The panel opens on the side of the bar away from the text ([FloatingToolbar]). [place] puts the bar next to
 * what it acts on.
 */
@Composable
internal fun SelectionToolbar(
    looks: ToolLooks,
    marked: AnnotationType?,
    actions: SelectionActions,
    place: (bar: IntSize, area: IntSize) -> BarPlacement,
) {
    var panel by remember { mutableStateOf(false) } // opened by the colour dot
    val tool = marked?.takeIf { it in actions.types }
        ?: looks.current.takeIf { it in actions.types } ?: AnnotationType.HIGHLIGHT
    FloatingToolbar(
        panelOpen = panel,
        place = place,
        panel = { SelectionPanel(looks, tool, actions) },
        bar = {
            Row(Modifier.padding(horizontal = BarSide), verticalAlignment = Alignment.CenterVertically) {
                ColorDot(looks.of(tool).color, panel) { panel = !panel }
                BarDivider()
                MarkIconRow(marked, { looks.of(it).color }, types = actions.types, onPick = actions.onMark)
                BarDivider()
                IconAction(R.drawable.ic_mark_note, R.string.reader_annotation_note) {
                    actions.onMark(AnnotationType.NOTE)
                }
                actions.onLookUp?.let { IconAction(R.drawable.ic_mark_lookup, R.string.reader_select_lookup, it) }
                IconAction(actions.last.icon, actions.last.label, actions.onCopy)
            }
        },
    )
}

@Composable
private fun SelectionPanel(
    looks: ToolLooks,
    tool: AnnotationType,
    actions: SelectionActions,
) {
    val strength: HighlightStrengthViewModel = hiltViewModel()
    val style = looks.of(tool)
    val rowShape = Modifier
        .fillMaxWidth()
        .padding(horizontal = PanelPadding)
        .clip(RoundedCornerShape(12.dp))
        .background(MaterialTheme.colorScheme.surfaceVariant)
    Column(Modifier.padding(bottom = PanelBottom)) {
        ColorRow(style.color, Modifier.fillMaxWidth().padding(vertical = PanelGap)) { actions.onColor(tool, it) }
        // a highlight has a strength, a line has a thickness
        if (AnnotationStroke.appliesTo(tool)) {
            StrokeRow(style.stroke, style.color, rowShape) { actions.onStroke(tool, it) }
        } else {
            StrengthRow(HighlightLook.strength, style.color, rowShape, strength::set)
        }
    }
}

/** Icon button (Note, Copy, Delete) as big as the mark icons; [label] is its spoken name (no visible text). */
@Composable
private fun IconAction(
    @DrawableRes icon: Int,
    @StringRes label: Int,
    onClick: () -> Unit,
) {
    val text = stringResource(label)
    Box(
        Modifier
            .size(ActionSize)
            .clip(CircleShape)
            .clickable(onClickLabel = text, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = text },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(ActionGlyph),
            tint = MaterialTheme.colorScheme.primary,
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
