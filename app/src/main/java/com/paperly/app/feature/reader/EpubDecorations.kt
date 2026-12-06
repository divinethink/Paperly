package com.paperly.app.feature.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paperly.app.domain.reader.AnnotationColor
import com.paperly.app.domain.reader.AnnotationStroke
import com.paperly.app.domain.reader.AnnotationType
import com.paperly.app.domain.reader.EpubAnnotation
import kotlinx.coroutines.awaitCancellation
import org.readium.r2.navigator.DecorableNavigator
import org.readium.r2.navigator.Decoration
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Locator

private const val ANNOTATION_GROUP = "annotations"

/** Every mark is drawn with [EpubLineStyle]; a mark over several blocks gives one decoration per block. */
internal fun EpubAnnotation.toDecorations(highlightAlpha: Float, darkPage: Boolean): List<Decoration> {
    val locator = decodeLocator(locatorJson) ?: return emptyList()
    val shade = (if (type == AnnotationType.NOTE) AnnotationColor.BLUE else color ?: AnnotationColor.defaultFor(type))
        .argb()
    val tint = shade.toArgb()
    val glow = if (darkPage) EpubLineKind.HIGHLIGHT_PLAIN else EpubLineKind.HIGHLIGHT
    val style = when (type) {
        AnnotationType.HIGHLIGHT, AnnotationType.NOTE ->
            EpubLineStyle(glow, shade.copy(alpha = highlightAlpha).toArgb(), 0f)
        AnnotationType.UNDERLINE, AnnotationType.BOX -> EpubLineStyle(EpubLineKind.UNDERLINE, tint, weightDp())
        AnnotationType.SQUIGGLY -> EpubLineStyle(EpubLineKind.SQUIGGLY, tint, weightDp())
        AnnotationType.STRIKETHROUGH -> EpubLineStyle(EpubLineKind.STRIKETHROUGH, tint, weightDp())
    }
    val text = locator.text
    val parts = textParts(text.before.orEmpty(), text.highlight.orEmpty(), text.after.orEmpty())
    if (parts.size < 2) return listOf(Decoration(id = id, locator = locator, style = style))
    return parts.mapIndexed { index, part ->
        // a selector saved for the whole mark may not reach the later blocks: let the text alone place each part
        val own = locator.copy(
            locations = locator.locations.copy(otherLocations = emptyMap()),
            text = Locator.Text(before = part.before, highlight = part.text, after = part.after),
        )
        Decoration(id = partId(id, index), locator = own, style = style)
    }
}

private fun EpubAnnotation.weightDp(): Float = (stroke ?: AnnotationStroke.MEDIUM).dp

/** Draws saved annotations in the book and opens the tap popup when one is tapped. */
@OptIn(ExperimentalReadiumApi::class)
@Composable
internal fun EpubDecorationEffect(annotations: EpubAnnotationController, darkPage: Boolean) {
    val activity = LocalContext.current as FragmentActivity
    val items by annotations.items.collectAsStateWithLifecycle()
    val alpha = HighlightLook.strength.alpha
    LaunchedEffect(items, alpha, darkPage) {
        EpubFragmentHost.awaitNavigator(activity)
            .applyDecorations(items.flatMap { it.toDecorations(alpha, darkPage) }, ANNOTATION_GROUP)
    }
    LaunchedEffect(annotations) {
        val navigator = EpubFragmentHost.awaitNavigator(activity)
        val listener = object : DecorableNavigator.Listener {
            override fun onDecorationActivated(event: DecorableNavigator.OnActivatedEvent): Boolean {
                val anchor = event.rect?.let {
                    EpubAnchor(it.left.toFloat(), it.top.toFloat(), it.right.toFloat(), it.bottom.toFloat())
                }
                annotations.onTapped(markIdOf(event.decoration.id), anchor)
                return true
            }
        }
        navigator.addDecorationListener(ANNOTATION_GROUP, listener)
        try {
            awaitCancellation()
        } finally {
            navigator.removeDecorationListener(listener)
        }
    }
}

@Composable
internal fun EpubAnnotationHost(editor: EpubAnnotationEditor?, controller: EpubAnnotationController) {
    val current = editor ?: return
    AnnotationEditorDialog(
        key = current,
        existing = current.existing?.toDialogModel(),
        initialType = controller.style.value.type,
        callbacks = EditorCallbacks({ controller.save(current, it) }, controller::delete, controller::close),
    )
}
