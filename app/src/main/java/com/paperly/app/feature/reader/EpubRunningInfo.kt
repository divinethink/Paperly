@file:OptIn(ExperimentalLayoutApi::class)

package com.paperly.app.feature.reader

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paperly.app.R
import com.paperly.app.domain.reader.ReaderTheme
import kotlin.math.roundToInt
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.services.positions

private const val INK_ALPHA = 0.6f
private const val PERCENT = 100
private val MinRoom = 16.dp // less system-bar room than this (landscape) would put the line on top of the book
private val SidePadding = 20.dp

/** What shows on the full page while the bars are hidden. */
@Composable
internal fun BoxScope.EpubPageExtras(
    barsVisible: Boolean,
    bookmarked: Boolean,
    state: EpubUiState,
    position: Locator?,
) {
    EpubFullPageHints(barsVisible, bookmarked)
    if (!barsVisible && state.publication != null) EpubRunningInfo(state, position)
}

/**
 * Full-page reading, like an e-reader: the chapter name above the page; time left in the chapter and the page number
 * below it. Both sit in the room kept for the system bars, so the book never re-flows. Must be in the page's box.
 */
@Composable
internal fun BoxScope.EpubRunningInfo(
    state: EpubUiState,
    position: Locator?,
    settings: EpubSettingsViewModel = hiltViewModel(),
) {
    val theme by settings.theme.collectAsStateWithLifecycle()
    val ink = pageInk(theme, isSystemInDarkTheme()).copy(alpha = INK_ALPHA)
    val top = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
    if (top >= MinRoom) {
        Text(
            position?.title?.takeIf { it.isNotBlank() } ?: state.title,
            Modifier.align(Alignment.TopCenter).offset(y = -top).height(top).fillMaxWidth()
                .padding(horizontal = SidePadding, vertical = 4.dp),
            color = ink,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall,
        )
    }
    if (bottom >= MinRoom) {
        RunningFooter(
            state.publication,
            position,
            ink,
            Modifier.align(Alignment.BottomCenter).offset(y = bottom).height(bottom),
        )
    }
}

@Composable
private fun RunningFooter(publication: Publication?, position: Locator?, ink: Color, modifier: Modifier) {
    val page = rememberPageNumber(publication, position)
    val minutes = rememberChapterMinutes(publication, position)
    val percent = "${((position?.locations?.totalProgression ?: 0.0) * PERCENT).roundToInt()}%"
    val style = MaterialTheme.typography.labelSmall
    Row(
        modifier.fillMaxWidth().padding(horizontal = SidePadding),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val left = minutes?.let { stringResource(R.string.epub_chapter_minutes, it) }.orEmpty()
        Text(left, color = ink, maxLines = 1, style = style)
        Text(listOfNotNull(page, percent).joinToString(" · "), color = ink, maxLines = 1, style = style)
    }
}

/** A chapter is one file of the book; its share of the book is its share of Readium's positions. */
@Composable
private fun rememberChapterMinutes(
    publication: Publication?,
    position: Locator?,
    pace: ReadingPaceViewModel = hiltViewModel(),
): Int? {
    val positions by produceState(emptyList<Locator>(), publication) { value = publication?.positions().orEmpty() }
    val here = position ?: return null
    if (positions.isEmpty()) return null
    val share = positions.count { it.href == here.href }.toFloat() / positions.size
    val left = chapterLeft(share, here.locations.progression)
    return if (share > 0f) pace.minutesFrom(1f - left) else null
}

/** What is still unread of a chapter, as a fraction of the whole book. */
internal fun chapterLeft(share: Float, progression: Double?): Float =
    share * (1f - (progression ?: 0.0).toFloat().coerceIn(0f, 1f))

private fun pageInk(theme: ReaderTheme, systemDark: Boolean): Color {
    val own = epubTextColor(theme, systemDark)
    return if (own != null) Color(own) else Color.Black
}
