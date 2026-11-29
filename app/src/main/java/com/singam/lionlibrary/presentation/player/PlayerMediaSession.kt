package com.singam.lionlibrary.presentation.player

import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.view.KeyEvent
import androidx.core.content.IntentCompat
import com.singam.lionlibrary.presentation.player.engine.EnginePlaybackState

/**
 * The platform routes headset buttons to this session only while the player owns the foreground.
 */
internal class PlayerMediaSession(context: Context, private val onAction: (PlayerAction) -> Unit) {
    private val session =
        MediaSession(context, "LionLibraryPlayer").apply {
            setCallback(
                object : MediaSession.Callback() {
                    override fun onMediaButtonEvent(intent: Intent): Boolean {
                        val key =
                            IntentCompat.getParcelableExtra(
                                intent,
                                Intent.EXTRA_KEY_EVENT,
                                KeyEvent::class.java,
                            ) ?: return false
                        if (
                            key.keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ||
                                key.keyCode == KeyEvent.KEYCODE_HEADSETHOOK
                        ) {
                            if (key.action == KeyEvent.ACTION_DOWN && key.repeatCount == 0)
                                dispatch(PlayerAction.OnPlayPause)
                            return true
                        }
                        return super.onMediaButtonEvent(intent)
                    }

                    override fun onPlay() = dispatch(PlayerAction.Play)

                    override fun onPause() = dispatch(PlayerAction.Pause)

                    override fun onSkipToNext() = dispatch(PlayerAction.OnPlayNext)

                    override fun onSkipToPrevious() = dispatch(PlayerAction.OnPlayPrevious)
                }
            )
        }

    private fun dispatch(action: PlayerAction) {
        if (session.isActive) onAction(action)
    }

    fun setForeground(foreground: Boolean) {
        session.isActive = foreground
    }

    fun update(state: PlayerState, positionMs: Long) {
        val playable = state.failure == null && state.durationMs > 0
        var actions =
            if (playable)
                PlaybackState.ACTION_PLAY or
                    PlaybackState.ACTION_PAUSE or
                    PlaybackState.ACTION_PLAY_PAUSE
            else 0L
        if (state.hasNext) actions = actions or PlaybackState.ACTION_SKIP_TO_NEXT
        if (state.hasPrevious) actions = actions or PlaybackState.ACTION_SKIP_TO_PREVIOUS
        val playback =
            when {
                !playable -> PlaybackState.STATE_NONE
                state.isPlaying && state.playbackState == EnginePlaybackState.BUFFERING ->
                    PlaybackState.STATE_BUFFERING
                state.isPlaying -> PlaybackState.STATE_PLAYING
                else -> PlaybackState.STATE_PAUSED
            }
        val speed = if (state.isHoldSpeedActive) PlayerViewModel.HOLD_SPEED else state.playbackSpeed
        session.setPlaybackState(
            PlaybackState.Builder()
                .setActions(actions)
                .setState(playback, positionMs, if (state.isPlaying) speed else 0f)
                .build()
        )
        session.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, state.title)
                .putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, state.subtitle)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, state.durationMs)
                .build()
        )
    }

    fun release() = session.release()
}
