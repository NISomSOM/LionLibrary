package com.singam.lionlibrary.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import com.singam.lionlibrary.domain.model.DoubleTapSeekDirection
import com.singam.lionlibrary.domain.model.DoubleTapSeekDuration
import com.singam.lionlibrary.domain.model.PlayerGesture
import com.singam.lionlibrary.domain.model.PlayerGesturePreferences
import com.singam.lionlibrary.domain.model.ScanSummary
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by
    preferencesDataStore(name = "lionlibrary_settings")

private val portableMigrated = booleanPreferencesKey("portable_preferences_migrated")
private val Context.playbackDataStore: DataStore<Preferences> by
    preferencesDataStore(
        name = "lionlibrary_playback",
        produceMigrations = { context ->
            listOf(
                object : DataMigration<Preferences> {
                    override suspend fun shouldMigrate(currentData: Preferences) =
                        currentData[portableMigrated] != true

                    override suspend fun migrate(currentData: Preferences): Preferences {
                        val legacy = context.dataStore.data.first()
                        return currentData.toMutablePreferences().apply {
                            if (this[PreferencesKeys.FORCE_LIBVLC] == null)
                                this[PreferencesKeys.FORCE_LIBVLC] =
                                    legacy[PreferencesKeys.FORCE_LIBVLC] ?: false
                            if (this[PreferencesKeys.FORCE_EXTERNAL_PLAYER] == null)
                                this[PreferencesKeys.FORCE_EXTERNAL_PLAYER] =
                                    legacy[PreferencesKeys.FORCE_EXTERNAL_PLAYER] ?: false
                            this[portableMigrated] = true
                        }
                    }

                    override suspend fun cleanUp() {}
                }
            )
        },
    )

class PreferencesManager(context: Context) {
    private val portable = context.playbackDataStore

    private val dataStore = context.dataStore

    // A corrupt or unreadable file must not crash collectors; readers fall back to defaults.
    private val settingsData: Flow<Preferences> = dataStore.data.orDefaultsOnReadError()
    private val portableData: Flow<Preferences> = portable.data.orDefaultsOnReadError()

    val keyVerified: Flow<Boolean> = settingsData.map { it[PreferencesKeys.KEY_VERIFIED] ?: false }
    val setupDismissed: Flow<Boolean> = settingsData.map {
        it[PreferencesKeys.SETUP_DISMISSED] ?: false
    }
    val scanSummary: Flow<ScanSummary> = settingsData.map {
        val encoded = it[PreferencesKeys.SCAN_SUMMARY]
        if (encoded == null) ScanSummary()
        else
            try {
                Json.decodeFromString<ScanSummary>(encoded)
            } catch (_: SerializationException) {
                ScanSummary()
            }
    }

    suspend fun setSetupDismissed(value: Boolean) {
        dataStore.edit { it[PreferencesKeys.SETUP_DISMISSED] = value }
    }

    suspend fun setScanSummary(value: ScanSummary) {
        dataStore.edit {
            it[PreferencesKeys.SCAN_SUMMARY] =
                Json.encodeToString(
                    ScanSummary.serializer(),
                    value,
                )
        }
    }

    val tmdbApiKey: Flow<String> = settingsData.map { prefs ->
        prefs[PreferencesKeys.TMDB_API_KEY] ?: ""
    }

    val moviesFolderUri: Flow<String> = settingsData.map { prefs ->
        prefs[PreferencesKeys.MOVIES_FOLDER_URI] ?: ""
    }

    val showsFolderUri: Flow<String> = settingsData.map { prefs ->
        prefs[PreferencesKeys.SHOWS_FOLDER_URI] ?: ""
    }

    val lastScanTime: Flow<Long> = settingsData.map { prefs ->
        prefs[PreferencesKeys.LAST_SCAN_TIME] ?: 0L
    }

    suspend fun setTmdbApiKey(key: String, verified: Boolean) {
        dataStore.edit { prefs ->
            if (key.isBlank()) {
                prefs.remove(PreferencesKeys.TMDB_API_KEY)
                prefs.remove(PreferencesKeys.KEY_VERIFIED)
            } else {
                prefs[PreferencesKeys.TMDB_API_KEY] = key
                prefs[PreferencesKeys.KEY_VERIFIED] = verified
            }
        }
    }

    suspend fun setMoviesFolderUri(uri: String) {
        dataStore.edit { prefs -> prefs[PreferencesKeys.MOVIES_FOLDER_URI] = uri }
    }

    suspend fun setShowsFolderUri(uri: String) {
        dataStore.edit { prefs -> prefs[PreferencesKeys.SHOWS_FOLDER_URI] = uri }
    }

    suspend fun setLastScanTime(time: Long) {
        dataStore.edit { prefs -> prefs[PreferencesKeys.LAST_SCAN_TIME] = time }
    }

    val forceLibVlc: Flow<Boolean> = portableData.map { prefs ->
        prefs[PreferencesKeys.FORCE_LIBVLC] ?: false
    }

    suspend fun setForceLibVlc(enabled: Boolean) {
        portable.edit { prefs -> prefs[PreferencesKeys.FORCE_LIBVLC] = enabled }
    }

    val forceExternalPlayer: Flow<Boolean> = portableData.map { prefs ->
        prefs[PreferencesKeys.FORCE_EXTERNAL_PLAYER] ?: false
    }

    suspend fun setForceExternalPlayer(enabled: Boolean) {
        portable.edit { prefs -> prefs[PreferencesKeys.FORCE_EXTERNAL_PLAYER] = enabled }
    }

    /** Online intro/credits lookups; on by default. File chapters work regardless. */
    val onlineSkipTimes: Flow<Boolean> = portableData.map { prefs ->
        prefs[PreferencesKeys.ONLINE_SKIP_TIMES] ?: true
    }

    suspend fun setOnlineSkipTimes(enabled: Boolean) {
        portable.edit { prefs -> prefs[PreferencesKeys.ONLINE_SKIP_TIMES] = enabled }
    }

    /** Poster-to-Details flight; on by default. Off: plain fades and a banner hero. */
    val posterTransitions: Flow<Boolean> = portableData.map { prefs ->
        prefs[PreferencesKeys.POSTER_TRANSITIONS] ?: true
    }

    suspend fun setPosterTransitions(enabled: Boolean) {
        portable.edit { prefs -> prefs[PreferencesKeys.POSTER_TRANSITIONS] = enabled }
    }

    /** Blurred artwork behind Details; on by default. Off: solid black. */
    val detailsBlur: Flow<Boolean> = portableData.map { prefs ->
        prefs[PreferencesKeys.DETAILS_BLUR] ?: true
    }

    suspend fun setDetailsBlur(enabled: Boolean) {
        portable.edit { prefs -> prefs[PreferencesKeys.DETAILS_BLUR] = enabled }
    }

    /** Chapter marks and name on the player's seek bar; on by default. Display only. */
    val maxPlayerBrightness: Flow<Boolean> = portableData.map { prefs ->
        prefs[PreferencesKeys.MAX_PLAYER_BRIGHTNESS] ?: false
    }

    suspend fun setMaxPlayerBrightness(enabled: Boolean) {
        portable.edit { prefs -> prefs[PreferencesKeys.MAX_PLAYER_BRIGHTNESS] = enabled }
    }

    val showChapters: Flow<Boolean> = portableData.map { prefs ->
        prefs[PreferencesKeys.SHOW_CHAPTERS] ?: true
    }

    suspend fun setShowChapters(enabled: Boolean) {
        portable.edit { prefs -> prefs[PreferencesKeys.SHOW_CHAPTERS] = enabled }
    }

    val playerGestures: Flow<PlayerGesturePreferences> = portableData.map { prefs ->
        val previousDoubleTap = prefs[PreferencesKeys.LEGACY_DOUBLE_TAP_SEEK] ?: true
        PlayerGesturePreferences(
            doubleTapSeekBackward =
                prefs[PreferencesKeys.DOUBLE_TAP_SEEK_BACKWARD] ?: previousDoubleTap,
            doubleTapSeekForward =
                prefs[PreferencesKeys.DOUBLE_TAP_SEEK_FORWARD] ?: previousDoubleTap,
            holdForDoubleSpeed = prefs[PreferencesKeys.HOLD_FOR_DOUBLE_SPEED] ?: true,
            swipeSeek = prefs[PreferencesKeys.SWIPE_SEEK] ?: true,
            doubleTapBackwardDuration =
                DoubleTapSeekDuration.fromStoredSeconds(
                    prefs[PreferencesKeys.DOUBLE_TAP_BACKWARD_SECONDS],
                    prefs[PreferencesKeys.DOUBLE_TAP_BACKWARD_TICKS],
                ),
            doubleTapForwardDuration =
                DoubleTapSeekDuration.fromStoredSeconds(
                    prefs[PreferencesKeys.DOUBLE_TAP_FORWARD_SECONDS],
                    prefs[PreferencesKeys.DOUBLE_TAP_FORWARD_TICKS],
                ),
        )
    }

    suspend fun setPlayerGestureEnabled(gesture: PlayerGesture, enabled: Boolean) {
        val key =
            when (gesture) {
                PlayerGesture.DOUBLE_TAP_SEEK_BACKWARD -> PreferencesKeys.DOUBLE_TAP_SEEK_BACKWARD
                PlayerGesture.DOUBLE_TAP_SEEK_FORWARD -> PreferencesKeys.DOUBLE_TAP_SEEK_FORWARD
                PlayerGesture.HOLD_FOR_DOUBLE_SPEED -> PreferencesKeys.HOLD_FOR_DOUBLE_SPEED
                PlayerGesture.SWIPE_SEEK -> PreferencesKeys.SWIPE_SEEK
            }
        portable.edit { prefs -> prefs[key] = enabled }
    }

    suspend fun setDoubleTapSeekDuration(
        direction: DoubleTapSeekDirection,
        duration: DoubleTapSeekDuration,
    ) {
        val key =
            when (direction) {
                DoubleTapSeekDirection.BACKWARD -> PreferencesKeys.DOUBLE_TAP_BACKWARD_TICKS
                DoubleTapSeekDirection.FORWARD -> PreferencesKeys.DOUBLE_TAP_FORWARD_TICKS
            }
        portable.edit { prefs -> prefs[key] = duration.ticks }
    }
}

/** Emits empty preferences (so every key reads its default) when the file cannot be read. */
internal fun Flow<Preferences>.orDefaultsOnReadError(): Flow<Preferences> = catch { error ->
    if (error is IOException) emit(emptyPreferences()) else throw error
}
