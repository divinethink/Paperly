package com.paperly.app.feature.reader

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.media.session.MediaSession
import com.paperly.app.R

internal const val TTS_CHANNEL = "tts_playback"
internal const val TTS_ACTION_SHOW = "com.paperly.app.tts.SHOW"
internal const val TTS_ACTION_TOGGLE = "com.paperly.app.tts.TOGGLE"
internal const val TTS_ACTION_NEXT = "com.paperly.app.tts.NEXT"
internal const val TTS_ACTION_PREVIOUS = "com.paperly.app.tts.PREVIOUS"
internal const val TTS_ACTION_STOP = "com.paperly.app.tts.STOP"

internal fun createTtsChannel(context: Context) {
    val channel = NotificationChannel(
        TTS_CHANNEL,
        context.getString(R.string.tts_channel_name),
        NotificationManager.IMPORTANCE_LOW,
    )
    context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
}

/** The ongoing "reading aloud" notification with previous, play/pause, next and stop. */
internal fun ttsNotification(context: Context, session: MediaSession, title: String, playing: Boolean): Notification {
    val toggle = if (playing) {
        ttsAction(context, android.R.drawable.ic_media_pause, R.string.tts_pause, TTS_ACTION_TOGGLE)
    } else {
        ttsAction(context, android.R.drawable.ic_media_play, R.string.tts_play, TTS_ACTION_TOGGLE)
    }
    val previous = ttsAction(context, android.R.drawable.ic_media_previous, R.string.tts_previous, TTS_ACTION_PREVIOUS)
    val next = ttsAction(context, android.R.drawable.ic_media_next, R.string.tts_next, TTS_ACTION_NEXT)
    val stop = ttsAction(context, android.R.drawable.ic_menu_close_clear_cancel, R.string.tts_close, TTS_ACTION_STOP)
    val style = Notification.MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(0, 1, 2)
    return Notification.Builder(context, TTS_CHANNEL)
        .setSmallIcon(R.drawable.ic_tts_notification)
        .setContentTitle(title.ifBlank { context.getString(R.string.app_name) })
        .setContentText(context.getString(R.string.tts_notification_text))
        .setContentIntent(openAppIntent(context))
        .setVisibility(Notification.VISIBILITY_PUBLIC)
        .setOnlyAlertOnce(true)
        .addAction(previous)
        .addAction(toggle)
        .addAction(next)
        .addAction(stop)
        .setStyle(style)
        .build()
}

private fun ttsAction(context: Context, icon: Int, label: Int, action: String): Notification.Action {
    val intent = Intent(context, TtsPlaybackService::class.java).setAction(action)
    val pending = PendingIntent.getService(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
    val image = Icon.createWithResource(context, icon)
    return Notification.Action.Builder(image, context.getString(label), pending).build()
}

private fun openAppIntent(context: Context): PendingIntent? {
    val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
    return PendingIntent.getActivity(context, 0, launch, PendingIntent.FLAG_IMMUTABLE)
}
