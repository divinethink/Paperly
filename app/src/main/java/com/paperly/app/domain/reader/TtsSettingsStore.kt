package com.paperly.app.domain.reader

import kotlinx.coroutines.flow.Flow

/** Read-aloud speed (1.0 = normal), kept for the next time. */
interface TtsSettingsStore {
    val speed: Flow<Float>

    suspend fun setSpeed(value: Float)
}

const val TTS_SPEED_MIN = 0.75f
const val TTS_SPEED_MAX = 2f
