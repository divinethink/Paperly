package com.paperly.app.feature.reader

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.paperly.app.domain.reader.lookFor

private val PopupWidth = 300.dp
private val DividerSide = 16.dp
private val IconCell = 48.dp
private val IconGlyph = 24.dp

/**
 * Tap on a saved mark: colours and Highlight/Underline (not for notes) change it at once; Edit opens the full dialog,
 * Delete removes it, Cancel (or a tap elsewhere) closes the popup. Same box as the navigator.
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

    // the popup stays open, so colour, type and thickness can be changed one after another
    fun change(type: AnnotationType, color: AnnotationColor, stroke: AnnotationStroke?) {
        annotations.save(EpubAnnotationEditor(null, item), AnnotationContent(type, color, item.noteText, stroke))
        annotations.setStyle(AnnotateStyle(type, color, stroke ?: tools.lookFor(type).stroke))
    }
    Column(Modifier.padding(top = 6.dp, bottom = 4.dp)) {
        if (item.type != AnnotationType.NOTE) {
            val current = item.color ?: AnnotationColor.defaultFor(item.type)
            ColorRow(current, Modifier.fillMaxWidth()) { change(item.type, it, item.stroke) }
            val colorOf = { type: AnnotationType -> if (type == item.type) current else tools.lookFor(type).color }
            MarkIconRow(item.type, colorOf, Modifier.fillMaxWidth()) {
                if (it != item.type) change(it, tools.lookFor(it).color, tools.lookFor(it).stroke)
            }
            if (AnnotationStroke.appliesTo(item.type)) {
                StrokeRow(item.stroke ?: AnnotationStroke.MEDIUM, current, Modifier.fillMaxWidth()) {
                    change(item.type, current, it)
                }
            } else {
                val strength: HighlightStrengthViewModel = hiltViewModel()
                StrengthRow(HighlightLook.strength, current, Modifier.fillMaxWidth(), strength::set)
            }
        }
        HorizontalDivider(Modifier.padding(horizontal = DividerSide), color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            MenuIcon(R.drawable.ic_mark_note, R.string.reader_annotation_edit) {
                annotations.startEdit(item.id)
                annotations.dismissTap()
            }
            MenuIcon(R.drawable.ic_mark_delete, R.string.reader_annotation_delete, MaterialTheme.colorScheme.error) {
                annotations.delete(item.id)
                annotations.dismissTap()
            }
            MenuIcon(R.drawable.ic_mark_close, R.string.action_cancel) { annotations.dismissTap() }
        }
    }
}

/** Icon-only button of the popup's last row; [label] is its spoken name (no visible text). */
@Composable
private fun MenuIcon(
    @DrawableRes icon: Int,
    @StringRes label: Int,
    tint: Color = Color.Unspecified,
    onClick: () -> Unit,
) {
    val text = stringResource(label)
    val color = if (tint == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else tint
    Box(
        Modifier
            .size(IconCell)
            .clip(CircleShape)
            .clickable(onClickLabel = text, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = text },
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(IconGlyph), tint = color)
    }
}
