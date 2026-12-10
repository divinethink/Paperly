package com.paperly.app.feature.settings

import android.content.Context
import android.content.Intent
import android.content.IntentSender
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paperly.app.domain.auth.AuthRepository
import com.paperly.app.domain.auth.AuthState
import com.paperly.app.domain.auth.DriveAuth
import com.paperly.app.domain.auth.DriveToken
import com.paperly.app.domain.auth.SignInResult
import com.paperly.app.domain.backup.DriveBackupStore
import com.paperly.app.domain.backup.DriveResult
import com.paperly.app.domain.sync.SyncQueue
import com.paperly.app.domain.sync.SyncQueueCounts
import com.paperly.app.domain.sync.SyncSettings
import com.paperly.app.domain.sync.SyncStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [consent] is set while Drive access still has to be allowed; [consentDenied] after the user said no. */
data class SyncAccountUiState(
    val busy: Boolean = false,
    val result: SignInResult? = null,
    val detail: String? = null,
    val consent: IntentSender? = null,
    val consentDenied: Boolean = false,
    /** Set while Drive file access has to be allowed before book sync can start. */
    val libraryConsent: IntentSender? = null,
    val libraryFailed: Boolean = false,
)

@Suppress("TooManyFunctions") // small state/event handlers, same pattern as ReaderViewModel
@HiltViewModel
class SyncAccountViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val syncQueue: SyncQueue,
    private val driveAuth: DriveAuth,
    private val syncSettings: SyncSettings,
    private val driveFiles: DriveBackupStore,
    syncStatus: SyncStatus,
) : ViewModel() {
    /** null until the first emission, so the UI never flashes a wrong "signed out". */
    val account: StateFlow<AuthState?> = auth.state
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val paused: StateFlow<Boolean> = syncSettings.paused
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val libraryFiles: StateFlow<Boolean> = syncSettings.libraryFiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val queueCounts: StateFlow<SyncQueueCounts> = syncStatus.queueCounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SyncQueueCounts(0, 0, 0))

    private val _ui = MutableStateFlow(SyncAccountUiState())
    val ui: StateFlow<SyncAccountUiState> = _ui

    fun signIn(activity: Context) {
        if (_ui.value.busy) return // double-tap guard
        _ui.update { it.copy(busy = true, result = null, detail = null) }
        viewModelScope.launch {
            val result = auth.signIn(activity)
            if (result == SignInResult.SIGNED_IN) syncQueue.kick()
            val failed = result != SignInResult.SIGNED_IN
            _ui.update {
                it.copy(
                    busy = false,
                    result = result.takeIf { failed },
                    detail = auth.lastErrorDetail.takeIf { failed },
                )
            }
        }
    }

    fun signOut(activity: Context) {
        viewModelScope.launch {
            auth.signOut(activity)
            _ui.value = SyncAccountUiState()
        }
    }

    /** Asks whether Drive access is already allowed; if not, [SyncAccountUiState.consent] is filled. */
    fun refreshAccess() {
        viewModelScope.launch { apply(driveAuth.token(), afterConsent = false) }
    }

    fun onConsentResult(data: Intent?) {
        viewModelScope.launch { apply(driveAuth.tokenFromConsent(data), afterConsent = true) }
    }

    fun setPaused(value: Boolean) {
        viewModelScope.launch {
            syncSettings.setPaused(value)
            syncQueue.kick()
        }
    }

    /** Book sync: switching on first makes sure Drive file access is allowed (the consent screen if not). */
    fun setLibraryFiles(on: Boolean) {
        viewModelScope.launch {
            _ui.update { it.copy(libraryFailed = false) }
            if (!on) {
                syncSettings.setLibraryFiles(false)
                return@launch
            }
            when (val access = driveFiles.access()) {
                is DriveResult.Ok -> enableLibraryFiles()
                is DriveResult.NeedsConsent -> _ui.update { it.copy(libraryConsent = access.request) }
                DriveResult.NotSignedIn, DriveResult.Failed -> _ui.update { it.copy(libraryFailed = true) }
            }
        }
    }

    fun libraryConsentLaunched() {
        _ui.update { it.copy(libraryConsent = null) }
    }

    fun onLibraryConsentResult(data: Intent?) {
        viewModelScope.launch {
            if (driveFiles.consentGranted(data)) enableLibraryFiles() else _ui.update { it.copy(libraryFailed = true) }
        }
    }

    private suspend fun enableLibraryFiles() {
        syncSettings.setLibraryFiles(true)
        syncQueue.allFilesChanged()
        syncQueue.kick()
    }

    fun retryFailed() {
        viewModelScope.launch { syncQueue.retryFailed() }
    }

    private suspend fun apply(token: DriveToken, afterConsent: Boolean) {
        when (token) {
            is DriveToken.Ready -> {
                _ui.update { it.copy(consent = null, consentDenied = false) }
                if (afterConsent) syncQueue.resumeDeferred()
            }
            is DriveToken.NeedsConsent -> _ui.update { it.copy(consent = token.request, consentDenied = afterConsent) }
            DriveToken.Unavailable -> _ui.update { it.copy(consent = null, consentDenied = afterConsent) }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
