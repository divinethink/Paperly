package com.paperly.app.feature.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paperly.app.domain.reader.AnnotateStyleStore
import com.paperly.app.domain.reader.HighlightStrength
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

/** The strength every highlight is drawn with; snapshot state, so pages redraw as soon as it changes. */
internal object HighlightLook {
    var strength by mutableStateOf(HighlightStrength.MEDIUM)
}

@HiltViewModel
class HighlightStrengthViewModel @Inject constructor(
    private val store: AnnotateStyleStore,
) : ViewModel() {
    init {
        viewModelScope.launch { store.highlightStrength.collect { HighlightLook.strength = it } }
    }

    fun set(strength: HighlightStrength) {
        viewModelScope.launch { store.saveHighlightStrength(strength) }
    }
}
