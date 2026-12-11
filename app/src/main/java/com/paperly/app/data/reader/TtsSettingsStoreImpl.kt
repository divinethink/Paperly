package com.paperly.app.data.reader

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import com.paperly.app.domain.reader.TTS_SPEED_MAX
import com.paperly.app.domain.reader.TTS_SPEED_MIN
import com.paperly.app.domain.reader.TtsSettingsStore
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map

@Singleton
class TtsSettingsStoreImpl @Inject constructor(
    private val store: DataStore<Preferences>,
) : TtsSettingsStore {

    // Additive key; missing or out-of-range = normal speed.
    override val speed: Flow<Float> = store.data
        .catch { if (it is IOException) emptyFlow<Preferences>() else throw it }
        .map { (it[SPEED_KEY] ?: 1f).coerceIn(TTS_SPEED_MIN, TTS_SPEED_MAX) }

    override suspend fun setSpeed(value: Float) {
        store.edit { it[SPEED_KEY] = value.coerceIn(TTS_SPEED_MIN, TTS_SPEED_MAX) }
    }

    private companion object {
        val SPEED_KEY = floatPreferencesKey("tts_speed")
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class TtsSettingsModule {
    @Binds
    abstract fun bindTtsSettingsStore(impl: TtsSettingsStoreImpl): TtsSettingsStore
}
