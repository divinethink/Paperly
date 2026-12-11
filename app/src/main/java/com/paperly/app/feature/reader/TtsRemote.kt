package com.paperly.app.feature.reader

/** What the lock-screen and notification buttons can ask the running read-aloud to do. */
internal interface TtsRemoteControl {
    fun toggle()

    fun play()

    fun pause()

    fun next()

    fun previous()

    fun stop()
}

/** The read-aloud that is running now (null when none); the service forwards button presses to it. */
internal object TtsRemote {
    @Volatile
    var control: TtsRemoteControl? = null
}
