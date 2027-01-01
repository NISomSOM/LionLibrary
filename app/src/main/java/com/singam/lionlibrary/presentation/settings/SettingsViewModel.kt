package com.singam.lionlibrary.presentation.settings

import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.singam.lionlibrary.R
import com.singam.lionlibrary.domain.model.*
import com.singam.lionlibrary.domain.repository.FolderAccessRepository
import com.singam.lionlibrary.domain.repository.MetadataRepository
import com.singam.lionlibrary.domain.repository.OnlineSubtitleRepository
import com.singam.lionlibrary.domain.repository.SettingsRepository
import com.singam.lionlibrary.domain.repository.WatchProgressRepository
import com.singam.lionlibrary.domain.usecase.ScanCoordinator
import com.singam.lionlibrary.domain.usecase.ScanRunState
import com.singam.lionlibrary.domain.usecase.ScanTrigger
import com.singam.lionlibrary.presentation.common.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Stable
data class SettingsState(
    val hasCustomTmdbApiKey: Boolean = false,
    val hasBundledTmdbApiKey: Boolean = false,
    val apiKeyLoaded: Boolean = true,
    val keyVerified: Boolean = false,
    val keyChecking: Boolean = false,
    val scanRun: ScanRunState = ScanRunState(),
    val apiKeyInput: String = "",
    val moviesFolderUri: String = "",
    val showsFolderUri: String = "",
    val lastScanTime: Long = 0L,
    val isScanning: Boolean = false,
    val scanProgress: ScanProgress? = null,
    val showClearHistoryDialog: Boolean = false,
    val isApiKeySaved: Boolean = false,
    val subtitleKeyConfigured: Boolean? = null,
    val savingSubtitleKey: Boolean = false,
    val forceLibVlc: Boolean = false,
    val forceExternalPlayer: Boolean = false,
    val onlineSkipTimes: Boolean = true,
    val posterTransitions: Boolean = true,
    val navDraft: Set<String>? = null,
    val detailsBlur: Boolean = true,
    val maxPlayerBrightness: Boolean = false,
    val showChapters: Boolean = true,
    val playerGestures: PlayerGesturePreferences = PlayerGesturePreferences(),
) {
    val hasTmdbApiKey: Boolean
        get() = hasCustomTmdbApiKey || hasBundledTmdbApiKey
}

sealed interface SettingsAction {
    data class PlatformFailure(val error: DataError) : SettingsAction

    data class OnApiKeyInputChange(val value: String) : SettingsAction

    data object OnSaveApiKey : SettingsAction

    data object OnRemoveApiKey : SettingsAction

    data class OnSaveSubtitleKey(val key: String) : SettingsAction

    data class OnMoviesFolderSelected(val uri: String) : SettingsAction

    data class OnShowsFolderSelected(val uri: String) : SettingsAction

    data object OnCancelScan : SettingsAction

    data object OnScanLibrary : SettingsAction

    data object OnClearHistoryClick : SettingsAction

    data object OnConfirmClearHistory : SettingsAction

    data object OnDismissClearHistoryDialog : SettingsAction

    data class OnForceLibVlcToggle(val enabled: Boolean) : SettingsAction

    data class OnForceExternalPlayerToggle(val enabled: Boolean) : SettingsAction

    data class OnOnlineSkipTimesToggle(val enabled: Boolean) : SettingsAction

    data class OnPosterTransitionsToggle(val enabled: Boolean) : SettingsAction

    data object OpenNavigation : SettingsAction

    data object DismissNavigation : SettingsAction

    data object SaveNavigation : SettingsAction

    data class ToggleNavigation(val key: String) : SettingsAction

    data class OnDetailsBlurToggle(val enabled: Boolean) : SettingsAction

    data class OnMaxPlayerBrightnessToggle(val enabled: Boolean) : SettingsAction

    data class OnShowChaptersToggle(val enabled: Boolean) : SettingsAction

    data class OnPlayerGestureToggle(val gesture: PlayerGesture, val enabled: Boolean) :
        SettingsAction

    data class OnDoubleTapSeekDurationChange(
        val direction: DoubleTapSeekDirection,
        val duration: DoubleTapSeekDuration,
    ) : SettingsAction
}

sealed interface SettingsEvent {
    data class ShowSnackbar(val message: UiText) : SettingsEvent
}

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val watchProgressRepository: WatchProgressRepository,
    private val metadataRepository: MetadataRepository,
    private val scanCoordinator: ScanCoordinator,
    private val folderAccess: FolderAccessRepository,
    private val subtitleRepository: OnlineSubtitleRepository,
) : ViewModel() {

    private val _state =
        MutableStateFlow(
            SettingsState(
                hasBundledTmdbApiKey = settingsRepository.hasBundledTmdbApiKey,
                apiKeyLoaded = false,
            )
        )
    val state = _state.asStateFlow()

    private val _events = Channel<SettingsEvent>()
    val events = _events.receiveAsFlow()

    init {
        loadSettings()
        launchSetting {
            subtitleRepository.apiKeyConfigured.collect { configured ->
                _state.update { it.copy(subtitleKeyConfigured = configured) }
            }
        }
        observeScans()
        launchSetting {
            settingsRepository.playerGestures.collect { gestures ->
                _state.update { it.copy(playerGestures = gestures) }
            }
        }
    }

    fun onAction(action: SettingsAction) {
        when (action) {
            is SettingsAction.PlatformFailure ->
                launchSetting { _events.send(SettingsEvent.ShowSnackbar(action.error.toUiText())) }
            is SettingsAction.OnApiKeyInputChange -> {
                _state.update {
                    if (it.apiKeyLoaded && !it.keyChecking)
                        it.copy(
                            apiKeyInput = action.value,
                            isApiKeySaved = false,
                            keyVerified = false,
                        )
                    else it
                }
            }
            is SettingsAction.OnSaveApiKey -> saveApiKey()
            is SettingsAction.OnRemoveApiKey -> removeApiKey()
            is SettingsAction.OnSaveSubtitleKey -> saveSubtitleKey(action.key)
            is SettingsAction.OnMoviesFolderSelected ->
                setFolder(
                    uri = action.uri,
                    previous = _state.value.moviesFolderUri,
                    otherRoot = { _state.value.showsFolderUri },
                ) { uri ->
                    settingsRepository.setMoviesFolderUri(uri)
                    _state.update { it.copy(moviesFolderUri = uri) }
                }
            is SettingsAction.OnShowsFolderSelected ->
                setFolder(
                    uri = action.uri,
                    previous = _state.value.showsFolderUri,
                    otherRoot = { _state.value.moviesFolderUri },
                ) { uri ->
                    settingsRepository.setShowsFolderUri(uri)
                    _state.update { it.copy(showsFolderUri = uri) }
                }

            is SettingsAction.OnCancelScan -> scanCoordinator.cancelScan()
            is SettingsAction.OnScanLibrary -> triggerScan()
            is SettingsAction.OnClearHistoryClick -> {
                _state.update { it.copy(showClearHistoryDialog = true) }
            }
            is SettingsAction.OnConfirmClearHistory -> clearHistory()
            is SettingsAction.OnDismissClearHistoryDialog -> {
                _state.update { it.copy(showClearHistoryDialog = false) }
            }
            is SettingsAction.OnForceLibVlcToggle -> toggleForceLibVlc(action.enabled)
            is SettingsAction.OnForceExternalPlayerToggle ->
                toggleForceExternalPlayer(action.enabled)
            is SettingsAction.OnOnlineSkipTimesToggle -> toggleOnlineSkipTimes(action.enabled)
            is SettingsAction.OnPosterTransitionsToggle -> togglePosterTransitions(action.enabled)
            SettingsAction.OpenNavigation ->
                launchSetting {
                    val hidden = settingsRepository.hiddenNavItems.first()
                    _state.update { it.copy(navDraft = hidden) }
                }
            SettingsAction.DismissNavigation -> _state.update { it.copy(navDraft = null) }
            is SettingsAction.ToggleNavigation ->
                _state.update { state ->
                    val draft = state.navDraft ?: return@update state
                    state.copy(
                        navDraft =
                            if (action.key in draft) draft - action.key else draft + action.key
                    )
                }
            SettingsAction.SaveNavigation ->
                _state.value.navDraft?.let { draft ->
                    _state.update { it.copy(navDraft = null) }
                    launchSetting { settingsRepository.setHiddenNavItems(draft) }
                }
            is SettingsAction.OnDetailsBlurToggle -> toggleDetailsBlur(action.enabled)
            is SettingsAction.OnMaxPlayerBrightnessToggle ->
                launchSetting {
                    settingsRepository.setMaxPlayerBrightness(action.enabled)
                    _state.update { it.copy(maxPlayerBrightness = action.enabled) }
                }
            is SettingsAction.OnShowChaptersToggle -> toggleShowChapters(action.enabled)
            is SettingsAction.OnPlayerGestureToggle ->
                launchSetting {
                    settingsRepository.setPlayerGestureEnabled(action.gesture, action.enabled)
                }
            is SettingsAction.OnDoubleTapSeekDurationChange ->
                launchSetting {
                    settingsRepository.setDoubleTapSeekDuration(action.direction, action.duration)
                }
        }
    }

    private fun launchSetting(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _events.send(SettingsEvent.ShowSnackbar(DataError.STORAGE.toUiText()))
            }
        }
    }

    private fun loadSettings() {
        launchSetting {
            val apiKey = settingsRepository.customTmdbApiKey.first()
            val moviesFolderUri = settingsRepository.moviesFolderUri.first()
            val showsFolderUri = settingsRepository.showsFolderUri.first()

            val lastScanTime = settingsRepository.lastScanTime.first()
            val verified = settingsRepository.keyVerified.first()

            _state.update {
                it.copy(
                    hasCustomTmdbApiKey = apiKey.isNotBlank(),
                    apiKeyLoaded = true,
                    apiKeyInput = apiKey,
                    moviesFolderUri = moviesFolderUri,
                    showsFolderUri = showsFolderUri,
                    lastScanTime = lastScanTime,
                    keyVerified = verified,
                    isApiKeySaved = apiKey.isNotBlank(),
                )
            }

            settingsRepository.forceLibVlc.first().let { forced ->
                _state.update { it.copy(forceLibVlc = forced) }
            }

            settingsRepository.forceExternalPlayer.first().let { forced ->
                _state.update { it.copy(forceExternalPlayer = forced) }
            }

            settingsRepository.onlineSkipTimes.first().let { enabled ->
                _state.update { it.copy(onlineSkipTimes = enabled) }
            }

            settingsRepository.posterTransitions.first().let { enabled ->
                _state.update { it.copy(posterTransitions = enabled) }
            }

            settingsRepository.detailsBlur.first().let { enabled ->
                _state.update { it.copy(detailsBlur = enabled) }
            }

            settingsRepository.maxPlayerBrightness.first().let { enabled ->
                _state.update { it.copy(maxPlayerBrightness = enabled) }
            }

            settingsRepository.showChapters.first().let { enabled ->
                _state.update { it.copy(showChapters = enabled) }
            }
        }
    }

    private fun saveApiKey() {
        val key = state.value.apiKeyInput.trim()
        if (key.isEmpty()) return
        changeApiKey {
            val verified =
                when (val result = metadataRepository.validateKey(key)) {
                    is OperationResult.Success -> true
                    is OperationResult.Failure -> {
                        if (result.error != DataError.OFFLINE) {
                            _events.send(SettingsEvent.ShowSnackbar(result.error.toUiText()))
                            return@changeApiKey
                        }
                        false
                    }
                }
            settingsRepository.setTmdbApiKey(key, verified)
            _state.update {
                it.copy(
                    hasCustomTmdbApiKey = true,
                    apiKeyInput = key,
                    isApiKeySaved = true,
                    keyVerified = verified,
                )
            }
            val message = if (verified) R.string.key_verified else R.string.key_unverified
            _events.send(SettingsEvent.ShowSnackbar(UiText.Resource(message)))
        }
    }

    private fun removeApiKey() {
        if (!state.value.hasCustomTmdbApiKey) return
        changeApiKey {
            settingsRepository.setTmdbApiKey("")
            _state.update {
                it.copy(
                    hasCustomTmdbApiKey = false,
                    apiKeyInput = "",
                    isApiKeySaved = false,
                    keyVerified = false,
                )
            }
        }
    }

    private fun changeApiKey(change: suspend () -> Unit) {
        val current = state.value
        if (!current.apiKeyLoaded || current.keyChecking) return
        _state.update { it.copy(keyChecking = true) }
        launchSetting {
            try {
                change()
            } finally {
                _state.update { it.copy(keyChecking = false) }
            }
        }
    }

    private fun saveSubtitleKey(value: String) {
        if (state.value.subtitleKeyConfigured == null || state.value.savingSubtitleKey) return
        _state.update { it.copy(savingSubtitleKey = true) }
        launchSetting {
            try {
                subtitleRepository.setApiKey(value.trim().take(256))
            } finally {
                _state.update { it.copy(savingSubtitleKey = false) }
            }
        }
    }

    /**
     * Saves the new root, then gives back the replaced root's grant unless the new or the other
     * root still relies on that tree. The grant is released only after the new choice is stored.
     */
    private fun setFolder(
        uri: String,
        previous: String,
        otherRoot: () -> String,
        save: suspend (String) -> Unit,
    ) {
        launchSetting {
            save(uri)
            if (previous.isNotBlank() && previous != uri)
                folderAccess.releaseIfUnused(previous, listOf(uri, otherRoot()))
        }
    }

    private fun triggerScan() {
        if (_state.value.isScanning) return
        scanCoordinator.startScan(ScanTrigger.MANUAL)
    }

    // Scans run in the app-wide coordinator; this mirrors them (manual or auto) into the UI.
    private fun observeScans() {
        launchSetting {
            scanCoordinator.state.collect { run ->
                _state.update {
                    it.copy(
                        isScanning = run.isScanning,
                        scanProgress = run.progress,
                        scanRun = run,
                        lastScanTime =
                            if (run.summary.outcome == ScanOutcome.COMPLETE) run.summary.finishedAt
                            else it.lastScanTime,
                    )
                }
            }
        }
    }

    private fun clearHistory() {
        launchSetting {
            watchProgressRepository.clearAll()
            _state.update { it.copy(showClearHistoryDialog = false) }
            _events.send(SettingsEvent.ShowSnackbar(UiText.Resource(R.string.history_cleared)))
        }
    }

    private fun toggleForceLibVlc(enabled: Boolean) {
        launchSetting {
            settingsRepository.setForceLibVlc(enabled)
            _state.update { it.copy(forceLibVlc = enabled) }
        }
    }

    private fun toggleForceExternalPlayer(enabled: Boolean) {
        launchSetting {
            settingsRepository.setForceExternalPlayer(enabled)
            _state.update { it.copy(forceExternalPlayer = enabled) }
        }
    }

    private fun toggleOnlineSkipTimes(enabled: Boolean) {
        launchSetting {
            settingsRepository.setOnlineSkipTimes(enabled)
            _state.update { it.copy(onlineSkipTimes = enabled) }
        }
    }

    private fun togglePosterTransitions(enabled: Boolean) {
        launchSetting {
            settingsRepository.setPosterTransitions(enabled)
            _state.update { it.copy(posterTransitions = enabled) }
        }
    }

    private fun toggleDetailsBlur(enabled: Boolean) {
        launchSetting {
            settingsRepository.setDetailsBlur(enabled)
            _state.update { it.copy(detailsBlur = enabled) }
        }
    }

    private fun toggleShowChapters(enabled: Boolean) {
        launchSetting {
            settingsRepository.setShowChapters(enabled)
            _state.update { it.copy(showChapters = enabled) }
        }
    }
}
