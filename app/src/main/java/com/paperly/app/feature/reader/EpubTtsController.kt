package com.paperly.app.feature.reader

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.readium.navigator.media.tts.AndroidTtsNavigator
import org.readium.navigator.media.tts.AndroidTtsNavigatorFactory
import org.readium.navigator.media.tts.TtsNavigator
import org.readium.navigator.media.tts.android.AndroidTtsPreferences
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication

internal enum class TtsProblem { UNSUPPORTED, FAILED }

/** What the control bar shows. [active] = the bar is open (even when paused). */
internal data class TtsUi(
    val active: Boolean = false,
    val playing: Boolean = false,
    val speed: Float = 1f,
    val problem: TtsProblem? = null,
)

internal val TTS_SPEEDS = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)

/**
 * Read-aloud for one EPUB (notification controls via [TtsPlaybackService] when notifications are on).
 * Every Readium TTS call lives in this one file, so a Readium upgrade touches only here. Nothing is
 * created until [start]; [stop] always releases the engine.
 */
@OptIn(ExperimentalReadiumApi::class)
internal class EpubTtsController(
    private val application: Application,
    private val publication: Publication,
    private val scope: CoroutineScope,
    private val settings: EpubTtsViewModel,
) : TtsRemoteControl {
    private val _ui = MutableStateFlow(TtsUi())
    val ui: StateFlow<TtsUi> = _ui.asStateFlow()
    private val _spoken = MutableStateFlow<Locator?>(null)

    /** The sentence being read now (the page follows and highlights it). */
    val spoken: StateFlow<Locator?> = _spoken.asStateFlow()
    private var navigator: AndroidTtsNavigator? = null
    private var watching: Job? = null
    private var starting = false
    private val title = publication.metadata.title.orEmpty()

    /** True when the lock-screen notification can show, so reading may go on with the screen off. */
    val keepsPlaying: Boolean get() = TtsPlayback.enabled(application)

    private val listener = object : TtsNavigator.Listener {
        override fun onStopRequested() = stop()
    }

    fun start(from: Locator?) {
        if (navigator != null || starting) return
        starting = true
        scope.launch {
            val speed = settings.speed.value
            val created = AndroidTtsNavigatorFactory(application, publication)?.let { factory ->
                factory.createNavigator(listener, from, AndroidTtsPreferences(speed = speed.toDouble())).getOrNull()
            }
            starting = false
            if (created == null) {
                _ui.value = TtsUi(active = true, speed = speed, problem = TtsProblem.UNSUPPORTED)
            } else {
                begin(created, speed)
            }
        }
    }

    private fun begin(created: AndroidTtsNavigator, speed: Float) {
        navigator = created
        TtsRemote.control = this
        _ui.value = TtsUi(active = true, playing = true, speed = speed)
        watching = scope.launch {
            launch { created.playback.collect { onPlayback(it.playWhenReady, it.state.javaClass.simpleName) } }
            launch { created.location.collect { _spoken.value = it.utteranceLocator } }
        }
        created.play()
        TtsPlayback.show(application, title, true)
    }

    // The state is read by its class name ("Failure", "Ended") so this stays independent of Readium's nested types.
    private fun onPlayback(playWhenReady: Boolean, state: String) {
        val failed = state == "Failure"
        val playing = playWhenReady && !failed && state != "Ended"
        _ui.update { it.copy(playing = playing, problem = if (failed) TtsProblem.FAILED else null) }
        TtsPlayback.show(application, title, playing)
    }

    override fun toggle() {
        val current = navigator ?: return
        if (_ui.value.playing) current.pause() else current.play()
    }

    override fun play() {
        if (!_ui.value.playing) navigator?.play()
    }

    override fun next() {
        navigator?.skipToNextUtterance()
    }

    override fun previous() {
        navigator?.skipToPreviousUtterance()
    }

    fun cycleSpeed() {
        val now = _ui.value.speed
        val next = TTS_SPEEDS.firstOrNull { it > now } ?: TTS_SPEEDS.first()
        _ui.update { it.copy(speed = next) }
        settings.saveSpeed(next)
        navigator?.submitPreferences(AndroidTtsPreferences(speed = next.toDouble()))
    }

    /** Pauses reading (screen left without lock-screen controls, call, headphones out). */
    override fun pause() {
        if (_ui.value.playing) navigator?.pause()
    }

    override fun stop() {
        watching?.cancel()
        watching = null
        runCatching { navigator?.close() }
        navigator = null
        if (TtsRemote.control === this) TtsRemote.control = null
        TtsPlayback.hide(application)
        _spoken.value = null
        _ui.update { TtsUi(speed = it.speed) }
    }
}
