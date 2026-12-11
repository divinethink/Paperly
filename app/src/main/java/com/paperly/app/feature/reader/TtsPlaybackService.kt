package com.paperly.app.feature.reader

import android.Manifest
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

private const val NOTIFICATION_ID = 4107
private const val SESSION_TAG = "PaperlyTts"
private const val EXTRA_TITLE = "title"
private const val EXTRA_PLAYING = "playing"

/**
 * Keeps EPUB read-aloud alive with the screen off: a media-playback foreground service that only shows the
 * notification and lock-screen controls and passes button presses to [TtsRemote]. The voice itself still
 * lives in [EpubTtsController]; this service holds no book data.
 */
class TtsPlaybackService : Service() {
    private var session: MediaSession? = null
    private var focus: AudioFocusRequest? = null
    private var noisy: BroadcastReceiver? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createTtsChannel(this)
        session = MediaSession(this, SESSION_TAG).apply {
            setCallback(TtsSessionCallback())
            isActive = true
        }
        // Headphones pulled out or Bluetooth lost: stop talking out loud.
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                TtsRemote.control?.pause()
            }
        }
        ContextCompat.registerReceiver(
            this,
            receiver,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        noisy = receiver
        TtsPlayback.live = this
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            TTS_ACTION_SHOW -> {
                render(intent.getStringExtra(EXTRA_TITLE).orEmpty(), intent.getBooleanExtra(EXTRA_PLAYING, false))
            }
            TTS_ACTION_TOGGLE -> TtsRemote.control?.toggle()
            TTS_ACTION_NEXT -> TtsRemote.control?.next()
            TTS_ACTION_PREVIOUS -> TtsRemote.control?.previous()
            TTS_ACTION_STOP -> stopReading()
        }
        return START_NOT_STICKY
    }

    private fun stopReading() {
        val control = TtsRemote.control
        if (control != null) control.stop() else stopSelf()
    }

    /** Shows or refreshes the notification and the lock-screen state (call on the main thread). */
    internal fun render(title: String, playing: Boolean) {
        val current = session ?: return
        current.setMetadata(MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, title).build())
        current.setPlaybackState(playbackState(playing))
        startForeground(
            NOTIFICATION_ID,
            ttsNotification(this, current, title, playing),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
        )
        if (playing) takeFocus() else releaseFocus()
    }

    // A call or another player takes the sound: pause instead of talking over it.
    private fun takeFocus() {
        if (focus != null) return
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener { change ->
                if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                    TtsRemote.control?.pause()
                }
            }
            .build()
        getSystemService(AudioManager::class.java).requestAudioFocus(request)
        focus = request
    }

    private fun releaseFocus() {
        val request = focus ?: return
        getSystemService(AudioManager::class.java).abandonAudioFocusRequest(request)
        focus = null
    }

    override fun onDestroy() {
        releaseFocus()
        noisy?.let { unregisterReceiver(it) }
        noisy = null
        session?.release()
        session = null
        if (TtsPlayback.live === this) TtsPlayback.live = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}

private fun playbackState(playing: Boolean): PlaybackState {
    val actions = PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
        PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_STOP
    return PlaybackState.Builder()
        .setActions(actions)
        .setState(
            if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
            PlaybackState.PLAYBACK_POSITION_UNKNOWN,
            if (playing) 1f else 0f,
        )
        .build()
}

/** Headset buttons and the lock-screen controls land here. */
private class TtsSessionCallback : MediaSession.Callback() {
    override fun onPlay() {
        TtsRemote.control?.play()
    }

    override fun onPause() {
        TtsRemote.control?.pause()
    }

    override fun onSkipToNext() {
        TtsRemote.control?.next()
    }

    override fun onSkipToPrevious() {
        TtsRemote.control?.previous()
    }

    override fun onStop() {
        TtsRemote.control?.stop()
    }
}

/** Entry points the read-aloud controller uses to start, refresh and end the service. */
internal object TtsPlayback {
    @Volatile
    var live: TtsPlaybackService? = null

    /** False when notifications are off (then reading pauses when the app leaves the screen, as before). */
    fun enabled(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** Android 13+ asks for notification permission at run time. */
    fun needsPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    fun show(context: Context, title: String, playing: Boolean) {
        if (!enabled(context)) return
        val running = live
        if (running != null) {
            running.render(title, playing)
        } else {
            val intent = Intent(context, TtsPlaybackService::class.java)
                .setAction(TTS_ACTION_SHOW)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_PLAYING, playing)
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }
    }

    fun hide(context: Context) {
        context.stopService(Intent(context, TtsPlaybackService::class.java))
    }
}
