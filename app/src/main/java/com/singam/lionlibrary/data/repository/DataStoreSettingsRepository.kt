package com.singam.lionlibrary.data.repository

import com.singam.lionlibrary.BuildConfig
import com.singam.lionlibrary.data.local.preferences.PreferencesManager
import com.singam.lionlibrary.domain.model.DoubleTapSeekDirection
import com.singam.lionlibrary.domain.model.DoubleTapSeekDuration
import com.singam.lionlibrary.domain.model.PlayerGesture
import com.singam.lionlibrary.domain.model.ScanSummary
import com.singam.lionlibrary.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class DataStoreSettingsRepository(private val preferencesManager: PreferencesManager) :
    SettingsRepository {

    override val keyVerified = preferencesManager.keyVerified
    override val setupDismissed = preferencesManager.setupDismissed
    override val scanSummary = preferencesManager.scanSummary

    override suspend fun setSetupDismissed(dismissed: Boolean) =
        preferencesManager.setSetupDismissed(dismissed)

    override suspend fun setScanSummary(summary: ScanSummary) =
        preferencesManager.setScanSummary(summary)

    override val hasBundledTmdbApiKey = BuildConfig.TMDB_API_KEY.isNotBlank()
    override val customTmdbApiKey: Flow<String> = preferencesManager.tmdbApiKey
    override val tmdbApiKey: Flow<String> = customTmdbApiKey.map {
        it.ifBlank { BuildConfig.TMDB_API_KEY }
    }
    override val moviesFolderUri: Flow<String> = preferencesManager.moviesFolderUri
    override val showsFolderUri: Flow<String> = preferencesManager.showsFolderUri

    override val lastScanTime: Flow<Long> = preferencesManager.lastScanTime

    override suspend fun setTmdbApiKey(key: String, verified: Boolean) =
        preferencesManager.setTmdbApiKey(key, verified)

    override suspend fun setMoviesFolderUri(uri: String) =
        preferencesManager.setMoviesFolderUri(uri)

    override suspend fun setShowsFolderUri(uri: String) = preferencesManager.setShowsFolderUri(uri)

    override suspend fun setLastScanTime(time: Long) = preferencesManager.setLastScanTime(time)

    override val forceLibVlc: Flow<Boolean> = preferencesManager.forceLibVlc

    override suspend fun setForceLibVlc(enabled: Boolean) =
        preferencesManager.setForceLibVlc(enabled)

    override val forceExternalPlayer: Flow<Boolean> = preferencesManager.forceExternalPlayer

    override suspend fun setForceExternalPlayer(enabled: Boolean) =
        preferencesManager.setForceExternalPlayer(enabled)

    override val onlineSkipTimes: Flow<Boolean> = preferencesManager.onlineSkipTimes

    override suspend fun setOnlineSkipTimes(enabled: Boolean) =
        preferencesManager.setOnlineSkipTimes(enabled)

    override val posterTransitions: Flow<Boolean> = preferencesManager.posterTransitions

    override suspend fun setPosterTransitions(enabled: Boolean) =
        preferencesManager.setPosterTransitions(enabled)

    override val detailsBlur: Flow<Boolean> = preferencesManager.detailsBlur

    override suspend fun setDetailsBlur(enabled: Boolean) =
        preferencesManager.setDetailsBlur(enabled)

    override val maxPlayerBrightness: Flow<Boolean> = preferencesManager.maxPlayerBrightness

    override suspend fun setMaxPlayerBrightness(enabled: Boolean) =
        preferencesManager.setMaxPlayerBrightness(enabled)

    override val showChapters: Flow<Boolean> = preferencesManager.showChapters

    override suspend fun setShowChapters(enabled: Boolean) =
        preferencesManager.setShowChapters(enabled)

    override val playerGestures = preferencesManager.playerGestures

    override suspend fun setPlayerGestureEnabled(gesture: PlayerGesture, enabled: Boolean) =
        preferencesManager.setPlayerGestureEnabled(gesture, enabled)

    override suspend fun setDoubleTapSeekDuration(
        direction: DoubleTapSeekDirection,
        duration: DoubleTapSeekDuration,
    ) = preferencesManager.setDoubleTapSeekDuration(direction, duration)
}
