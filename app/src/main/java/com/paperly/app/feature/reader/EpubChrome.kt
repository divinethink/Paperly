package com.paperly.app.feature.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.paperly.app.R
import kotlin.math.roundToInt
import kotlinx.coroutines.awaitCancellation
import org.readium.r2.navigator.input.InputListener
import org.readium.r2.navigator.input.TapEvent
import org.readium.r2.navigator.util.DirectionalNavigationAdapter
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication

private const val BAR_ALPHA = 1f
private const val PERCENT = 100
private const val NAV_BUTTON_DP = 48
private const val CONTENTS_PULL_DP = 6

@Composable
internal fun barColor(): Color = MaterialTheme.colorScheme.surface.copy(alpha = BAR_ALPHA)

internal data class EpubBarState(
    val canSearch: Boolean,
    val bookmarked: Boolean,
    val annotating: Boolean = false,
    val title: String = "",
)

internal class EpubBarActions(
    val onBack: () -> Unit,
    val onContents: () -> Unit,
    val onBookmark: () -> Unit,
    val onSearch: () -> Unit,
    val onAnnotate: () -> Unit,
    val onSettings: () -> Unit,
    val onListen: () -> Unit,
)

/** Overlay bar (toggling it never reflows the book): Back, Contents ... Search, Bookmark, Settings. */
@Composable
internal fun EpubTopBar(
    bar: EpubBarState,
    actions: EpubBarActions,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().background(barColor()).statusBarsPadding(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = actions.onBack, modifier = Modifier.size(NAV_BUTTON_DP.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.reader_back))
        }
        // Pulled toward Back (Contents is the book's index).
        IconButton(
            onClick = actions.onContents,
            modifier = Modifier.size(NAV_BUTTON_DP.dp).offset(x = (-CONTENTS_PULL_DP).dp),
        ) {
            Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.epub_toc))
        }
        ReaderBarTitle(bar.title)
        // Capability-aware: a book without a search service gets no button (not a disabled one).
        if (bar.canSearch) {
            IconButton(onClick = actions.onSearch) {
                Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.epub_search))
            }
        }
        IconButton(onClick = actions.onListen) {
            Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.tts_listen))
        }
        IconToggleButton(
            checked = bar.annotating,
            onCheckedChange = { actions.onAnnotate() },
            colors = IconButtonDefaults.iconToggleButtonColors(
                checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
        ) {
            Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.reader_annotate_mode))
        }
        IconButton(onClick = actions.onBookmark) {
            Icon(
                Icons.Filled.Star,
                contentDescription = stringResource(
                    if (bar.bookmarked) R.string.epub_bookmark_remove else R.string.epub_bookmark_add,
                ),
                tint = if (bar.bookmarked) MaterialTheme.colorScheme.primary else Color.Gray,
            )
        }
        IconButton(onClick = actions.onSettings) {
            Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.epub_settings))
        }
        trailing()
    }
}

/** Thin progress line + one row: chapter title on the left, "page · minutes · percent" on the right. */
@Composable
internal fun EpubBottomBar(
    locator: Locator?,
    minutesLeft: Int?,
    publication: Publication?,
    modifier: Modifier = Modifier,
) {
    val page = rememberPageNumber(publication, locator)
    val fraction = (locator?.locations?.totalProgression ?: 0.0).toFloat().coerceIn(0f, 1f)
    Column(modifier.fillMaxWidth().background(barColor()).navigationBarsPadding()) {
        LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            // the title gives way (ellipsis) so the numbers on the right always fit
            Text(
                locator?.title.orEmpty(),
                Modifier.weight(1f).padding(end = 12.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium,
            )
            val percent = "${(fraction * PERCENT).roundToInt()}%"
            val label = minutesLeft?.let { stringResource(R.string.reader_minutes_and_percent, it, percent) } ?: percent
            val info = listOfNotNull(page, label).joinToString(" · ")
            Text(info, maxLines = 1, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/**
 * A tap in the middle of the page (not on a link/annotation) toggles the bars. With [edgeTurn] on, a tap near the
 * left/right edge turns the page instead (Readium's own directional adapter; paged mode only, as in Readium).
 */
@OptIn(ExperimentalReadiumApi::class)
@Composable
internal fun EpubTapEffect(edgeTurn: Boolean, onTap: () -> Unit) {
    val activity = LocalContext.current as FragmentActivity
    val latest by rememberUpdatedState(onTap)
    LaunchedEffect(edgeTurn) {
        val navigator = EpubFragmentHost.awaitNavigator(activity)
        // Added first: listeners run in order and the first one that returns true wins.
        val edges = if (edgeTurn) DirectionalNavigationAdapter(navigator) else null
        val listener = object : InputListener {
            override fun onTap(event: TapEvent): Boolean {
                latest()
                return true
            }
        }
        edges?.let(navigator::addInputListener)
        navigator.addInputListener(listener)
        try {
            awaitCancellation()
        } finally {
            navigator.removeInputListener(listener)
            edges?.let(navigator::removeInputListener)
        }
    }
}
