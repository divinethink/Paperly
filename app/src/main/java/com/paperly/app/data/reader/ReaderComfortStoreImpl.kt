package com.paperly.app.data.reader

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import com.paperly.app.domain.reader.ReaderComfort
import com.paperly.app.domain.reader.ReaderComfortStore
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
class ReaderComfortStoreImpl @Inject constructor(
    private val store: DataStore<Preferences>,
) : ReaderComfortStore {

    // Additive keys; missing values fall back to the defaults (no migration). Absent brightness = system.
    override val comfort: Flow<ReaderComfort> = store.data
        .catch { if (it is IOException) emptyFlow<Preferences>() else throw it }
        .map {
            ReaderComfort(
                brightness = it[BRIGHTNESS_KEY],
                blueLight = it[BLUE_LIGHT_KEY] ?: 0f,
                keepAwake = it[KEEP_AWAKE_KEY] ?: false,
                hideBars = it[HIDE_BARS_KEY] ?: false,
                menuTipSeen = it[MENU_TIP_KEY] ?: false,
                blueLightAuto = it[BLUE_AUTO_KEY] ?: false,
                blueFromHour = it[BLUE_FROM_KEY] ?: ReaderComfort.DEFAULT_FROM_HOUR,
                blueUntilHour = it[BLUE_UNTIL_KEY] ?: ReaderComfort.DEFAULT_UNTIL_HOUR,
                eyeBreak = it[EYE_BREAK_KEY] ?: false,
                edgeTapTurn = it[EDGE_TAP_KEY] ?: true,
                volumeKeyTurn = it[VOLUME_KEY] ?: true,
                extraDim = it[EXTRA_DIM_KEY] ?: 0f,
                grayscale = it[GRAYSCALE_KEY] ?: false,
            ).clamped()
        }

    override suspend fun save(comfort: ReaderComfort) {
        val value = comfort.clamped()
        store.edit { prefs ->
            val brightness = value.brightness
            if (brightness == null) {
                prefs.remove(BRIGHTNESS_KEY)
            } else {
                prefs[BRIGHTNESS_KEY] = brightness
            }
            prefs[BLUE_LIGHT_KEY] = value.blueLight
            prefs[KEEP_AWAKE_KEY] = value.keepAwake
            prefs[HIDE_BARS_KEY] = value.hideBars
            prefs[MENU_TIP_KEY] = value.menuTipSeen
            prefs[BLUE_AUTO_KEY] = value.blueLightAuto
            prefs[BLUE_FROM_KEY] = value.blueFromHour
            prefs[BLUE_UNTIL_KEY] = value.blueUntilHour
            prefs[EYE_BREAK_KEY] = value.eyeBreak
            prefs[EDGE_TAP_KEY] = value.edgeTapTurn
            prefs[VOLUME_KEY] = value.volumeKeyTurn
            prefs[EXTRA_DIM_KEY] = value.extraDim
            prefs[GRAYSCALE_KEY] = value.grayscale
        }
    }

    private companion object {
        val BRIGHTNESS_KEY = floatPreferencesKey("reader_brightness")
        val BLUE_LIGHT_KEY = floatPreferencesKey("reader_blue_light")
        val KEEP_AWAKE_KEY = booleanPreferencesKey("reader_keep_awake")
        val HIDE_BARS_KEY = booleanPreferencesKey("reader_hide_bars")
        val MENU_TIP_KEY = booleanPreferencesKey("epub_menu_tip_seen")
        val BLUE_AUTO_KEY = booleanPreferencesKey("reader_blue_auto")
        val BLUE_FROM_KEY = intPreferencesKey("reader_blue_from")
        val BLUE_UNTIL_KEY = intPreferencesKey("reader_blue_until")
        val EYE_BREAK_KEY = booleanPreferencesKey("reader_eye_break")
        val EDGE_TAP_KEY = booleanPreferencesKey("reader_edge_tap")
        val VOLUME_KEY = booleanPreferencesKey("reader_volume_keys")
        val EXTRA_DIM_KEY = floatPreferencesKey("reader_extra_dim")
        val GRAYSCALE_KEY = booleanPreferencesKey("reader_grayscale")
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class ReaderComfortModule {
    @Binds
    abstract fun bindReaderComfortStore(impl: ReaderComfortStoreImpl): ReaderComfortStore
}
