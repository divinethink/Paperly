package com.paperly.app.feature.reader

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentContainerView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paperly.app.R
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.navigator.preferences.Theme
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication

/** Reader route: EPUB -> Readium navigator; everything else -> the existing PDF reader (unchanged). */
@Composable
fun ReaderRoute(
    onBack: () -> Unit,
    viewModel: EpubReaderViewModel = hiltViewModel(),
    comfortViewModel: ReaderComfortViewModel = hiltViewModel(),
    settingsViewModel: EpubSettingsViewModel = hiltViewModel(),
) {
    hiltViewModel<HighlightStrengthViewModel>() // loads the saved highlight strength for PDF and EPUB pages
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val comfort by comfortViewModel.comfort.collectAsStateWithLifecycle()
    val pageTheme by settingsViewModel.theme.collectAsStateWithLifecycle()
    ReadingTimeEffect()
    ReaderComfortEffect(comfort)
    EyeBreakEffect(comfort.eyeBreak)
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().grayscaleIf(comfort.grayscale)) {
            when {
                state.loading -> Unit
                !state.isEpub -> ReaderScreen(onBack = onBack)
                else -> EpubPageFrame(pageTheme) { EpubReaderScreen(state, viewModel, onBack) }
            }
        }
        ExtraDimOverlay(comfort)
        BlueLightOverlay(comfort)
        OrientationToggle(Modifier.align(Alignment.BottomEnd))
    }
}

@Composable
private fun EpubReaderScreen(
    state: EpubUiState,
    viewModel: EpubReaderViewModel,
    onBack: () -> Unit,
    settingsViewModel: EpubSettingsViewModel = hiltViewModel(),
    pace: ReadingPaceViewModel = hiltViewModel(),
) {
    val typography by settingsViewModel.typography.collectAsStateWithLifecycle()
    val theme by settingsViewModel.theme.collectAsStateWithLifecycle()
    val bookmarked by viewModel.isBookmarked.collectAsStateWithLifecycle()
    val position by viewModel.position.collectAsStateWithLifecycle()
    val editor by viewModel.annotations.editor.collectAsStateWithLifecycle()
    val minutesLeft = rememberMinutesLeft(position, pace)
    // While the fingers are down only the % badge changes; the book gets the new size once, after the save.
    val prefs = typography.toReadium(theme, isSystemInDarkTheme())
    val toc = remember(state.publication) { state.publication?.let { flattenToc(it.tableOfContents) }.orEmpty() }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showContents by rememberSaveable { mutableStateOf(false) }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    // Full page: the bars start hidden (shown at once when the book failed to open, so Back stays reachable).
    var barsVisible by rememberSaveable { mutableStateOf(state.publication == null) }
    EpubSystemBars(barsVisible || showSearch)
    val leave = rememberEpubQuickExit(viewModel, onBack)
    val tts = rememberEpubTts(state.publication)
    FlushOnPause(viewModel::flushProgress)
    Box(Modifier.fillMaxSize()) {
        if (state.publication == null) {
            Text(stringResource(R.string.reader_epub_failed))
        } else {
            EpubPageContent(state, viewModel, prefs, tts) { barsVisible = !barsVisible }
        }
        EpubFullPageHints(barsVisible, bookmarked)
        val actions = EpubBarActions(
            onBack = leave,
            onContents = { showContents = true },
            onBookmark = viewModel::toggleBookmark,
            onSearch = { showSearch = true },
            onAnnotate = viewModel.annotations::toggleMode,
            onSettings = { showSettings = true },
            onListen = { tts?.start(position) },
        )
        // The bars stay while searching (like the PDF reader); the search bar sits right under the top bar.
        val showBars = barsVisible || showSearch
        AnimatedVisibility(showBars, Modifier.align(Alignment.TopStart), enter = fadeIn(), exit = fadeOut()) {
            val bar = EpubBarState(state.searchable, bookmarked, title = state.title)
            Column {
                EpubTopOverlay(bar, actions, viewModel.annotations) {
                    if (viewModel.isQuick) EpubQuickMenu(viewModel)
                }
                if (showSearch) EpubSearchEntry(viewModel) { showSearch = false }
            }
        }
        EpubBottomArea(showBars, tts, Modifier.align(Alignment.BottomStart)) {
            EpubBottomBar(position, minutesLeft, state.publication)
        }
        EpubContentsPage(showContents, toc, viewModel) { showContents = false }
        EpubSettingsPage(showSettings, settingsViewModel) { showSettings = false }
    }
    EpubAnnotationHost(editor, viewModel.annotations)
}

/** Bottom of the page: the read-aloud controls (while open) above the bottom bar (while the bars show). */
@Composable
private fun EpubBottomArea(
    showBars: Boolean,
    tts: EpubTtsController?,
    modifier: Modifier,
    bottomBar: @Composable () -> Unit,
) {
    val listening by (tts?.ui ?: IDLE_TTS).collectAsStateWithLifecycle()
    Column(modifier) {
        if (tts != null && listening.active) EpubTtsBar(listening, tts, showBars)
        AnimatedVisibility(showBars, enter = fadeIn(), exit = fadeOut()) { bottomBar() }
    }
}

/** The book page with its popups, search highlights, pinch badge and tap handling. */
@Composable
private fun BoxScope.EpubPageContent(
    state: EpubUiState,
    viewModel: EpubReaderViewModel,
    prefs: EpubPreferences,
    tts: EpubTtsController?,
    onToggleBars: () -> Unit,
) {
    val position by viewModel.position.collectAsStateWithLifecycle()
    val pinch = rememberEpubPinch(hiltViewModel())
    val selection = remember { EpubSelectionTracker() }
    EpubBookView(state, viewModel, prefs, selection, pinch)
    EpubSearchHighlights(viewModel, prefs.theme == Theme.DARK)
    PopupDismissEffects(viewModel.annotations, position, tts, onToggleBars)
    PinchBadge(pinch, Modifier.align(Alignment.Center))
}

/** The Readium page view plus its mark popups; the frame around it already keeps the system-bar room. */
@Composable
private fun EpubBookView(
    state: EpubUiState,
    viewModel: EpubReaderViewModel,
    prefs: EpubPreferences,
    selection: EpubSelectionTracker,
    pinch: EpubPinchState,
) {
    val publication = state.publication ?: return
    Box(Modifier.fillMaxSize()) {
        val hooks = EpubHostHooks(viewModel.annotations, selection, pinch::onPinch)
        EpubNavigatorHost(publication, prefs, state.initialLocator, viewModel::onLocator, hooks)
        EpubSelectionPopup(selection, viewModel.annotations)
        EpubAnnotationPopup(viewModel.annotations)
        EpubUndoDelete(viewModel.annotations)
    }
}

/** A tap elsewhere or a page move closes the mark popup; a tap that only closed it does not also hide the bars. */
@Composable
private fun PopupDismissEffects(
    annotations: EpubAnnotationController,
    page: Any?,
    tts: EpubTtsController?,
    onToggleBars: () -> Unit,
) {
    val comfort by hiltViewModel<ReaderComfortViewModel>().comfort.collectAsStateWithLifecycle()
    val listening by (tts?.ui ?: IDLE_TTS).collectAsStateWithLifecycle()
    // While listening the volume keys change the volume (no page turn).
    EpubVolumeKeyEffect(comfort.volumeKeyTurn && !listening.active)
    EpubTapEffect(comfort.edgeTapTurn) { if (!annotations.dismissTap()) onToggleBars() }
    LaunchedEffect(page) { annotations.dismissTap() }
}

/** The preferences the book was last given (starts with the ones it was opened with). */
private class AppliedPrefs(var value: EpubPreferences)

/** What the navigator host reports to / gets from the screen (kept as one object: parameter limit). */
internal class EpubHostHooks(
    val annotations: EpubAnnotationController,
    val selection: EpubSelectionTracker,
    val onPinch: (Float, Boolean) -> Unit,
)

/** Saves reading position when the app leaves the foreground (activity lifecycle: no Compose-local needed). */
@Composable
private fun FlushOnPause(onPause: () -> Unit) {
    val activity = LocalContext.current as FragmentActivity
    DisposableEffect(activity) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_PAUSE) onPause() }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }
}

@OptIn(ExperimentalReadiumApi::class)
@Composable
private fun EpubNavigatorHost(
    publication: Publication,
    prefs: EpubPreferences,
    initialLocator: Locator?,
    onLocator: (Locator) -> Unit,
    hooks: EpubHostHooks,
) {
    val activity = LocalContext.current as FragmentActivity
    val configuration = rememberEpubConfiguration(hooks.selection)
    // Set synchronously (before the view is created) so the fragment factory is ready when the container attaches.
    remember(publication) {
        EpubFragmentHost.delegate = EpubNavigatorFactory(publication).createFragmentFactory(
            initialLocator = initialLocator,
            initialPreferences = prefs,
            configuration = configuration,
        )
    }
    EpubDecorationEffect(hooks.annotations, prefs.theme == Theme.DARK)
    // Position updates -> ViewModel (debounced save + bookmark state).
    LaunchedEffect(publication) {
        EpubFragmentHost.awaitNavigator(activity).currentLocator.collect { onLocator(it) }
    }
    // Later changes (settings dialog, theme) are pushed to the live navigator, and only real changes: the book
    // already has the first preferences, and a push that changes nothing must never move the page.
    val applied = remember(publication) { AppliedPrefs(prefs) }
    LaunchedEffect(prefs) {
        if (prefs == applied.value) return@LaunchedEffect
        val navigator = EpubFragmentHost.navigator(activity) ?: return@LaunchedEffect
        applied.value = prefs
        navigator.submitKeepingPosition(prefs)
    }
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context -> PinchLayout(context).apply { addView(navigatorContainer(context, activity)) } },
        update = { it.onPinch = hooks.onPinch },
        onRelease = {
            activity.supportFragmentManager.findFragmentById(R.id.epub_fragment_container)?.let {
                activity.supportFragmentManager.beginTransaction().remove(it).commitAllowingStateLoss()
            }
        },
    )
}

/** Fixed id + replace(): always a fresh fragment built by EpubFragmentHost's delegate. */
@OptIn(ExperimentalReadiumApi::class)
private fun navigatorContainer(context: Context, activity: FragmentActivity) =
    FragmentContainerView(context).apply {
        id = R.id.epub_fragment_container
        post {
            EpubFragmentHost.delegate?.let {
                activity.supportFragmentManager.beginTransaction()
                    .replace(id, EpubNavigatorFragment::class.java, null)
                    .commitNowAllowingStateLoss()
            }
        }
    }

/** Text selection only tells the Compose popup that a selection exists (the system menu stays empty). */
@OptIn(ExperimentalReadiumApi::class)
@Composable
private fun rememberEpubConfiguration(selection: EpubSelectionTracker): EpubNavigatorFragment.Configuration =
    remember {
        EpubNavigatorFragment.Configuration(
            decorationTemplates = epubDecorationTemplates(),
            selectionActionModeCallback = EpubSelectionMenu(selection::set),
            shouldApplyInsetsPadding = false,
        ).withBundledFonts()
    }

internal fun copyText(activity: FragmentActivity, text: String?) {
    if (text.isNullOrEmpty()) return
    val clipboard = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(null, text))
}
