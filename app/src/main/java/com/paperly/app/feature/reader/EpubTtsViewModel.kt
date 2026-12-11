package com.paperly.app.feature.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paperly.app.domain.reader.TtsSettingsStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Remembers the read-aloud speed between books. */
@HiltViewModel
class EpubTtsViewModel @Inject constructor(
    private val store: TtsSettingsStore,
) : ViewModel() {
    val speed: StateFlow<Float> = store.speed.stateIn(viewModelScope, SharingStarted.Eagerly, 1f)

    fun saveSpeed(value: Float) {
        viewModelScope.launch { store.setSpeed(value) }
    }
}
