package com.paperly.app.feature.reader

import android.Manifest
import android.app.Application
import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paperly.app.R
import kotlinx.coroutines.flow.MutableStateFlow
import org.readium.r2.navigator.Decoration
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication

private const val TTS_GROUP = "tts"
private const val TTS_ID = "tts-now"
private const val TTS_TINT = 0x66FFC107

/** Shown when there is no book yet, so callers always have a state to read. */
internal val IDLE_TTS = MutableStateFlow(TtsUi())

/**
 * The read-aloud controller for this book (null until the book is open). Pauses when the app leaves the
 * foreground unless the notification controls are available, stops and frees the voice engine when the
 * screen goes, and keeps the page on the spoken sentence.
 */
@Composable
internal fun rememberEpubTts(publication: Publication?): EpubTtsController? {
    val activity = LocalContext.current as FragmentActivity
    val scope = rememberCoroutineScope()
    val settings = hiltViewModel<EpubTtsViewModel>()
    val controller = remember(publication) {
        publication?.let { EpubTtsController(activity.application as Application, it, scope, settings) }
    }
    DisposableEffect(controller) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && controller?.keepsPlaying != true) controller?.pause()
        }
        activity.lifecycle.addObserver(observer)
        onDispose {
            activity.lifecycle.removeObserver(observer)
            controller?.stop()
        }
    }
    if (controller != null) FollowSpokenSentence(controller)
    return controller
}

/** Highlights the sentence being read and turns the page to it. */
@OptIn(ExperimentalReadiumApi::class)
@Composable
private fun FollowSpokenSentence(controller: EpubTtsController) {
    val activity = LocalContext.current as FragmentActivity
    val spoken by controller.spoken.collectAsStateWithLifecycle()
    LaunchedEffect(spoken) {
        val navigator = EpubFragmentHost.awaitNavigator(activity)
        val locator = spoken
        val items = locator?.let {
            listOf(Decoration(id = TTS_ID, locator = it, style = Decoration.Style.Highlight(tint = TTS_TINT)))
        }.orEmpty()
        navigator.applyDecorations(items, TTS_GROUP)
        if (locator != null) navigator.go(locator)
    }
}

/** Control row above the bottom bar: previous, play/pause, next, speed, close. */
@Composable
internal fun EpubTtsBar(ui: TtsUi, controller: EpubTtsController, barsVisible: Boolean, modifier: Modifier = Modifier) {
    val base = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer)
    Row(
        // the system navigation bar is already cleared by the bottom bar when that one is showing
        if (barsVisible) base else base.navigationBarsPadding(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (ui.problem != null) {
            TtsProblemRow(ui.problem, Modifier.weight(1f))
        } else {
            IconButton(onClick = controller::previous) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.tts_previous))
            }
            Button(onClick = controller::toggle) {
                Text(stringResource(if (ui.playing) R.string.tts_pause else R.string.tts_play))
            }
            IconButton(onClick = controller::next) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = stringResource(R.string.tts_next))
            }
            TextButton(onClick = controller::cycleSpeed) { Text("${ui.speed}x") }
            Spacer(Modifier.weight(1f))
        }
        IconButton(onClick = controller::stop) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.tts_close))
        }
    }
}

@Composable
private fun TtsProblemRow(problem: TtsProblem, modifier: Modifier) {
    val context = LocalContext.current
    Row(modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(if (problem == TtsProblem.UNSUPPORTED) R.string.tts_unavailable else R.string.tts_error),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
        )
        if (problem == TtsProblem.FAILED) {
            TextButton(onClick = {
                // Opens the phone's own voice-data installer; nothing happens if the phone has none.
                runCatching { context.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)) }
            }) { Text(stringResource(R.string.tts_install_voice)) }
        }
    }
}

/** Bottom of the page: the read-aloud controls (while open) above the bottom bar (while the bars show). */
@Composable
internal fun EpubBottomArea(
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

/** Top-bar entry that starts reading aloud from the current page. */
@Composable
internal fun ListenButton(tts: EpubTtsController?, position: Locator?) {
    val context = LocalContext.current
    // Notification permission is asked when reading starts; reading starts whatever the answer.
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tts?.start(position) }
    IconButton(onClick = {
        if (TtsPlayback.needsPermission(context)) {
            ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            tts?.start(position)
        }
    }) {
        Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.tts_listen))
    }
}
