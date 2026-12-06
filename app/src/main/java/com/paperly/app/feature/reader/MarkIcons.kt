package com.paperly.app.feature.reader

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperly.app.R
import com.paperly.app.domain.reader.AnnotationColor
import com.paperly.app.domain.reader.AnnotationStroke
import com.paperly.app.domain.reader.AnnotationType
import com.paperly.app.domain.reader.HighlightStrength
import kotlin.math.roundToInt

private val MarkButton = 42.dp
private val CompactMark = 32.dp // four mark icons (PDF, with Box) plus dot, Note, Copy must fit a narrow phone
private val DotSize = 22.dp
private val StrokeCell = 64.dp
private val StrokePreview = 36.dp
private const val PREVIEW_SCALE = 1.6f // the 0.8 dp thin line would be nearly invisible at true size
private val ChipSize = 32.dp
private val StrengthCell = 72.dp
private val SampleHeight = 28.dp
private val StrengthShape = RoundedCornerShape(14.dp)
private const val PERCENT = 100
private const val RING_ALPHA = 0.25f // outline of the colours that are not chosen
private const val LIGHT_COLOR = 0.5f // above this luminance the tick is drawn dark
private val MarkGlyph = 24.dp
private val MarkStroke = 2.dp
private const val FILL_ALPHA = 0.45f
private const val UNDER_AT = 0.92f
private const val MIDDLE_AT = 0.5f

/** The three text-mark types, in toolbar order (saved Strikethrough marks still show and can be edited). */
internal val MARK_TYPES = listOf(
    AnnotationType.HIGHLIGHT,
    AnnotationType.UNDERLINE,
    AnnotationType.SQUIGGLY,
)

/** PDF adds Box (a frame round the text) after the three. */
internal val PDF_MARK_TYPES = MARK_TYPES + AnnotationType.BOX

/**
 * One-tap mark buttons (Highlight, Underline, Squiggly): a letter "A" drawn with the mark in the
 * colour it will get ([colorOf]), so the toolbar previews the result. [selected] outlines one type.
 */
@Composable
internal fun MarkIconRow(
    selected: AnnotationType?,
    colorOf: (AnnotationType) -> AnnotationColor,
    modifier: Modifier = Modifier,
    types: List<AnnotationType> = MARK_TYPES,
    onPick: (AnnotationType) -> Unit,
) {
    Row(modifier, horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        val compact = types.size > MARK_TYPES.size
        types.forEach { type -> MarkIcon(type, colorOf(type).argb(), type == selected, compact) { onPick(type) } }
    }
}

@Composable
private fun MarkIcon(type: AnnotationType, tint: Color, selected: Boolean, compact: Boolean, onClick: () -> Unit) {
    val label = stringResource(typeLabel(type))
    val background = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    Box(
        Modifier
            .size(if (compact) CompactMark else MarkButton)
            .clip(CircleShape)
            .background(background)
            .clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(MarkGlyph)) { drawMark(type, tint) }
        // the box is just the empty frame; the other marks show their effect on a letter
        if (type != AnnotationType.BOX) {
            Text("A", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

private fun DrawScope.drawMark(type: AnnotationType, tint: Color) {
    val stroke = MarkStroke.toPx()
    fun line(at: Float) = drawLine(tint, Offset(0f, size.height * at), Offset(size.width, size.height * at), stroke)
    when (type) {
        AnnotationType.HIGHLIGHT -> drawRect(tint.copy(alpha = FILL_ALPHA))
        AnnotationType.SQUIGGLY -> drawSquiggle(tint, 0f, size.height * UNDER_AT, size.width, stroke / 2)
        AnnotationType.STRIKETHROUGH -> line(MIDDLE_AT)
        AnnotationType.BOX -> drawRect(tint, style = Stroke(stroke))
        else -> line(UNDER_AT)
    }
}

/** Round colour button of the toolbar: shows the colour the next mark gets; [open] = the colour/thickness panel. */
@Composable
internal fun ColorDot(color: AnnotationColor, open: Boolean, onClick: () -> Unit) {
    val label = stringResource(R.string.reader_annotation_color)
    val background = if (open) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    Box(
        Modifier
            .size(MarkButton)
            .clip(CircleShape)
            .background(background)
            .clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(DotSize).clip(CircleShape).background(color.argb()))
    }
}

/**
 * Light / Medium / Strong for all highlights. Each chip shows a real sample (the letter "A" on the fill, in the [color]
 * it will get) and its percentage, so the three steps can be told apart at a glance.
 */
@Composable
internal fun StrengthRow(
    selected: HighlightStrength,
    color: AnnotationColor,
    modifier: Modifier = Modifier,
    onPick: (HighlightStrength) -> Unit,
) {
    Row(modifier, horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        HighlightStrength.entries.forEach { option ->
            val label = stringResource(strengthLabel(option))
            val on = option == selected
            val edge = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            Column(
                Modifier
                    .heightIn(min = 48.dp)
                    .widthIn(min = StrengthCell)
                    .clip(StrengthShape)
                    .background(if (on) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                    .border(if (on) 2.dp else 1.dp, edge, StrengthShape)
                    .clickable(onClickLabel = label, role = Role.Button) { onPick(option) }
                    .semantics { contentDescription = label }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    Modifier
                        .width(StrokePreview)
                        .height(SampleHeight)
                        .clip(RoundedCornerShape(6.dp))
                        .background(color.argb().copy(alpha = option.alpha)),
                    Alignment.Center,
                ) {
                    Text(
                        "A",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text("${(option.alpha * PERCENT).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

private fun strengthLabel(strength: HighlightStrength): Int = when (strength) {
    HighlightStrength.LIGHT -> R.string.reader_annotation_strength_light
    HighlightStrength.MEDIUM -> R.string.reader_annotation_stroke_medium
    HighlightStrength.STRONG -> R.string.reader_annotation_strength_strong
}

/** Thin / Medium / Thick: each button previews its line in the [color] it will get. */
@Composable
internal fun StrokeRow(
    selected: AnnotationStroke,
    color: AnnotationColor,
    modifier: Modifier = Modifier,
    onPick: (AnnotationStroke) -> Unit,
) {
    Row(modifier, horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        AnnotationStroke.entries.forEach { option ->
            StrokeButton(option, color.argb(), option == selected) { onPick(option) }
        }
    }
}

@Composable
private fun StrokeButton(stroke: AnnotationStroke, tint: Color, selected: Boolean, onClick: () -> Unit) {
    val label = stringResource(strokeLabel(stroke))
    val background = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    Column(
        Modifier
            .heightIn(min = 48.dp)
            .widthIn(min = StrokeCell)
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Canvas(Modifier.width(StrokePreview).height(8.dp)) {
            val y = size.height / 2
            drawLine(tint, Offset(0f, y), Offset(size.width, y), (stroke.dp * PREVIEW_SCALE).dp.toPx())
        }
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

internal fun strokeLabel(stroke: AnnotationStroke): Int = when (stroke) {
    AnnotationStroke.THIN -> R.string.reader_annotation_stroke_thin
    AnnotationStroke.MEDIUM -> R.string.reader_annotation_stroke_medium
    AnnotationStroke.THICK -> R.string.reader_annotation_stroke_thick
}

/** Six colour circles; the chosen one carries a tick (dark on light colours, white on dark ones). */
@Composable
internal fun ColorRow(selected: AnnotationColor, modifier: Modifier = Modifier, onPick: (AnnotationColor) -> Unit) {
    Row(modifier, horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        AnnotationColor.entries.forEach { option ->
            val name = stringResource(colorLabel(option))
            val on = option == selected
            val tick = if (option.argb().luminance() > LIGHT_COLOR) Color.Black else Color.White
            Box(
                Modifier
                    .size(48.dp)
                    .selectable(selected = on, onClick = { onPick(option) }, role = Role.RadioButton)
                    .semantics { contentDescription = name },
                contentAlignment = Alignment.Center,
            ) {
                val ring = MaterialTheme.colorScheme.onSurface.copy(alpha = if (on) 1f else RING_ALPHA)
                Box(
                    Modifier
                        .size(ChipSize)
                        .clip(CircleShape)
                        .background(option.argb())
                        .border(if (on) 2.dp else 1.dp, ring, CircleShape),
                    Alignment.Center,
                ) {
                    if (on) Text("\u2713", color = tick, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        }
    }
}
