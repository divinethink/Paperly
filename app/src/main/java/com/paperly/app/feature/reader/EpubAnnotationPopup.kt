package com.paperly.app.feature.reader

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paperly.app.R
import com.paperly.app.domain.reader.AnnotateStyle
import com.paperly.app.domain.reader.AnnotationColor
import com.paperly.app.domain.reader.AnnotationContent
import com.paperly.app.domain.reader.AnnotationStroke
import com.paperly.app.domain.reader.AnnotationType
import com.paperly.app.domain.reader.EpubAnnotation
import com.paperly.app.domain.reader.HighlightStrength
import com.paperly.app.domain.reader.lookFor
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private val PopupWidth = 308.dp
private val PopupSide = 6.dp
private val PopupVertical = 4.dp
private val ActionCell = 40.dp
private val ActionGlyph = 22.dp
private val ChipShape = RoundedCornerShape(12.dp)
private val ChipMinWidth = 56.dp
private val ChipHeight = 40.dp
private val SegmentShape = RoundedCornerShape(12.dp)
private val RowGap = 8.dp
private val ActionDividerHeight = 20.dp
private val UndoBottom = 72.dp
private const val PERCENT = 100
private const val UNDO_MS = 5_000L

/** The next entry of [all] after [current], wrapping round: what a tap on the strength/thickness chip does. */
internal fun <T> nextOf(current: T, all: List<T>): T = all[(all.indexOf(current) + 1) % all.size]

/** Changes one mark: new type, colour and (for lines) thickness. */
private typealias PopupStyleChange = (AnnotationType, AnnotationColor, AnnotationStroke?) -> Unit

/**
 * Tap on a saved mark: two rows. Row one = the six colours; row two = Highlight/Underline/Squiggly, one chip that
 * steps through the strength (highlight) or thickness (line), then Edit and Delete. Everything but Edit/Delete changes
 * the mark at once and the popup stays open; a tap elsewhere closes it. Same box as the navigator.
 */
@Composable
internal fun EpubAnnotationPopup(annotations: EpubAnnotationController) {
    val tap by annotations.tapped.collectAsStateWithLifecycle()
    val items by annotations.items.collectAsStateWithLifecycle()
    val shown = tap ?: return
    val item = items.firstOrNull { it.id == shown.id } ?: return
    PopupBox(shown.anchor, Modifier.width(PopupWidth)) { TappedMenu(item, annotations) }
}

@Composable
private fun TappedMenu(item: EpubAnnotation, annotations: EpubAnnotationController) {
    val tools by annotations.tools.collectAsStateWithLifecycle()
    val isNote = item.type == AnnotationType.NOTE
    val current = item.color ?: AnnotationColor.defaultFor(item.type)
    val change: PopupStyleChange = { type, color, stroke ->
        annotations.save(EpubAnnotationEditor(null, item), AnnotationContent(type, color, item.noteText, stroke))
        annotations.setStyle(AnnotateStyle(type, color, stroke ?: tools.lookFor(type).stroke))
    }
    Column(Modifier.padding(horizontal = PopupSide, vertical = PopupVertical)) {
        if (!isNote) ColorRow(current, Modifier.fillMaxWidth()) { change(item.type, it, item.stroke) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (!isNote) {
                TypeSegment(item, current, tools, change)
                Spacer(Modifier.width(RowGap))
                LevelChip(item, current, change)
            }
            Spacer(Modifier.weight(1f))
            MenuIcon(R.drawable.ic_mark_note, R.string.reader_annotation_edit) {
                annotations.startEdit(item.id)
                annotations.dismissTap()
            }
            Box(Modifier.width(1.dp).height(ActionDividerHeight).background(MaterialTheme.colorScheme.outlineVariant))
            MenuIcon(R.drawable.ic_mark_delete, R.string.reader_annotation_delete, MaterialTheme.colorScheme.error) {
                annotations.delete(item.id)
                annotations.dismissTap()
            }
        }
    }
}

/** Highlight / Underline / Squiggly in one rounded box; the picked mark's own type is filled. */
@Composable
private fun TypeSegment(
    item: EpubAnnotation,
    current: AnnotationColor,
    tools: Map<AnnotationType, AnnotateStyle>,
    change: PopupStyleChange,
) {
    val colorOf = { type: AnnotationType -> if (type == item.type) current else tools.lookFor(type).color }
    Box(Modifier.clip(SegmentShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
        MarkIconRow(item.type, colorOf) {
            if (it != item.type) change(it, tools.lookFor(it).color, tools.lookFor(it).stroke)
        }
    }
}

/**
 * One chip, one tap = the next step: a highlight shows its strength (30 / 45 / 55 %, the same for every highlight),
 * a line shows its thickness (Thin / Medium / Thick).
 */
@Composable
private fun LevelChip(item: EpubAnnotation, color: AnnotationColor, change: PopupStyleChange) {
    val strength: HighlightStrengthViewModel = hiltViewModel()
    val line = AnnotationStroke.appliesTo(item.type)
    val stroke = item.stroke ?: AnnotationStroke.MEDIUM
    val label = if (line) {
        stringResource(strokeLabel(stroke))
    } else {
        "${(HighlightLook.strength.alpha * PERCENT).roundToInt()}%"
    }
    val step: () -> Unit = {
        if (line) {
            change(item.type, color, nextOf(stroke, AnnotationStroke.entries))
        } else {
            strength.set(nextOf(HighlightLook.strength, HighlightStrength.entries))
        }
    }
    Box(
        Modifier
            .heightIn(min = ChipHeight)
            .widthIn(min = ChipMinWidth)
            .clip(ChipShape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, ChipShape)
            .clickable(onClickLabel = label, role = Role.Button, onClick = step)
            .semantics { contentDescription = label }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

/** Icon-only button of the popup's second row; [label] is its spoken name (no visible text). */
@Composable
private fun MenuIcon(
    @DrawableRes icon: Int,
    @StringRes label: Int,
    tint: Color = Color.Unspecified,
    onClick: () -> Unit,
) {
    val text = stringResource(label)
    val color = if (tint == Color.Unspecified) MaterialTheme.colorScheme.onSurface else tint
    Box(
        Modifier
            .size(ActionCell)
            .clip(CircleShape)
            .clickable(onClickLabel = text, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = text },
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(ActionGlyph), tint = color)
    }
}

/** "Annotation deleted · Undo" bar near the bottom for a few seconds after a mark is deleted. */
@Composable
internal fun EpubUndoDelete(annotations: EpubAnnotationController) {
    val deleted by annotations.deleted.collectAsStateWithLifecycle()
    val mark = deleted ?: return
    var gone by remember(mark.id) { mutableStateOf(false) }
    LaunchedEffect(mark.id) {
        delay(UNDO_MS)
        gone = true
    }
    if (gone) return
    UndoBar {
        // the mark comes back in the same place with the same look and note (it gets a new id)
        val color = mark.color ?: AnnotationColor.defaultFor(mark.type)
        val content = AnnotationContent(mark.type, color, mark.noteText, mark.stroke)
        annotations.save(EpubAnnotationEditor(mark.locatorJson, null), content)
        gone = true
    }
}

@Composable
private fun UndoBar(onUndo: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(bottom = UndoBottom), contentAlignment = Alignment.BottomCenter) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.inverseSurface,
            shadowElevation = 6.dp,
        ) {
            Row(
                Modifier.padding(start = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.reader_annotation_deleted),
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(onClick = onUndo) {
                    Text(
                        stringResource(R.string.reader_annotation_undo),
                        color = MaterialTheme.colorScheme.inversePrimary,
                    )
                }
            }
        }
    }
}
