package com.singam.lionlibrary.domain.repository

import com.singam.lionlibrary.domain.model.DoubleTapSeekDirection
import com.singam.lionlibrary.domain.model.DoubleTapSeekDuration
import com.singam.lionlibrary.domain.model.PlayerGesture
import com.singam.lionlibrary.domain.model.PlayerGesturePreferences
import com.singam.lionlibrary.domain.model.ScanSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

interface SettingsRepository {
    val keyVerified: Flow<Boolean>
    val scanSummary: Flow<ScanSummary>

    suspend fun setScanSummary(summary: ScanSummary)

    /** Key used for TMDB requests. A saved custom key takes precedence over the bundled key. */
    val tmdbApiKey: Flow<String>

    val customTmdbApiKey: Flow<String>
        get() = tmdbApiKey

    val hasBundledTmdbApiKey: Boolean
        get() = false

    val moviesFolderUri: Flow<String>
    val showsFolderUri: Flow<String>

    val lastScanTime: Flow<Long>

    /** Saves the custom key and its verification status together. An empty key removes it. */
    suspend fun setTmdbApiKey(key: String, verified: Boolean = false)

    suspend fun setMoviesFolderUri(uri: String)

    suspend fun setShowsFolderUri(uri: String)

    suspend fun setLastScanTime(time: Long)

    val forceLibVlc: Flow<Boolean>

    suspend fun setForceLibVlc(enabled: Boolean)

    val forceExternalPlayer: Flow<Boolean>

    suspend fun setForceExternalPlayer(enabled: Boolean)

    /** Whether the player may look up intro/credits times online (TheIntroDB/SkipDB). */
    val onlineSkipTimes: Flow<Boolean>

    suspend fun setOnlineSkipTimes(enabled: Boolean)

    /**
     * Whether a tapped poster flies into the Details page (on) or the page simply fades in with a
     * banner hero (off). Defaults keep test doubles that do not care working.
     */
    val posterTransitions: Flow<Boolean>
        get() = flowOf(true)

    suspend fun setPosterTransitions(enabled: Boolean) {}

    /**
     * Whether the Details page sits on a blurred copy of the title's artwork (on) or on solid black
     * (off).
     */
    val detailsBlur: Flow<Boolean>
        get() = flowOf(true)

    suspend fun setDetailsBlur(enabled: Boolean) {}

    val hiddenNavItems: Flow<Set<String>>
        get() = flowOf(emptySet())

    suspend fun setHiddenNavItems(items: Set<String>) {}

    val maxPlayerBrightness: Flow<Boolean>
        get() = flowOf(false)

    suspend fun setMaxPlayerBrightness(enabled: Boolean) {}

    /**
     * Whether the player draws chapter marks and the chapter name on the seek bar. Display only:
     * chapter-based skip buttons work either way.
     */
    val showChapters: Flow<Boolean>
        get() = flowOf(true)

    suspend fun setShowChapters(enabled: Boolean) {}

    val playerGestures: Flow<PlayerGesturePreferences>
        get() = flowOf(PlayerGesturePreferences())

    suspend fun setPlayerGestureEnabled(gesture: PlayerGesture, enabled: Boolean) {}

    suspend fun setDoubleTapSeekDuration(
        direction: DoubleTapSeekDirection,
        duration: DoubleTapSeekDuration,
    ) {}
}
