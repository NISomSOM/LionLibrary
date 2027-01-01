package com.singam.lionlibrary.data.local.preferences

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey

object PreferencesKeys {
    val KEY_VERIFIED = booleanPreferencesKey("key_verified")
    val SCAN_SUMMARY = stringPreferencesKey("scan_summary")

    val TMDB_API_KEY = stringPreferencesKey("tmdb_api_key")
    val MOVIES_FOLDER_URI = stringPreferencesKey("movies_folder_uri")
    val SHOWS_FOLDER_URI = stringPreferencesKey("shows_folder_uri")

    val LAST_SCAN_TIME = longPreferencesKey("last_scan_time")

    val FORCE_LIBVLC = booleanPreferencesKey("force_libvlc")
    val FORCE_EXTERNAL_PLAYER = booleanPreferencesKey("force_external_player")
    val ONLINE_SKIP_TIMES = booleanPreferencesKey("online_skip_times")
    val POSTER_TRANSITIONS = booleanPreferencesKey("poster_transitions")
    val HIDDEN_NAV_ITEMS = stringSetPreferencesKey("hidden_nav_items")
    val DETAILS_BLUR = booleanPreferencesKey("details_blur")
    val MAX_PLAYER_BRIGHTNESS = booleanPreferencesKey("max_player_brightness")
    val SHOW_CHAPTERS = booleanPreferencesKey("show_chapters")
    val LEGACY_DOUBLE_TAP_SEEK = booleanPreferencesKey("double_tap_seek")
    val DOUBLE_TAP_SEEK_BACKWARD = booleanPreferencesKey("double_tap_seek_backward")
    val DOUBLE_TAP_SEEK_FORWARD = booleanPreferencesKey("double_tap_seek_forward")
    val DOUBLE_TAP_BACKWARD_TICKS = intPreferencesKey("double_tap_backward_centiseconds")
    val DOUBLE_TAP_FORWARD_TICKS = intPreferencesKey("double_tap_forward_centiseconds")
    val DOUBLE_TAP_BACKWARD_SECONDS = intPreferencesKey("double_tap_backward_seconds")
    val DOUBLE_TAP_FORWARD_SECONDS = intPreferencesKey("double_tap_forward_seconds")
    val HOLD_FOR_DOUBLE_SPEED = booleanPreferencesKey("hold_for_double_speed")
    val SWIPE_SEEK = booleanPreferencesKey("swipe_seek")
}
