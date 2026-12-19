package com.singam.lionlibrary.presentation.player.engine

import android.net.Uri
import android.view.ViewGroup
import com.singam.lionlibrary.domain.model.EngineType
import com.singam.lionlibrary.domain.model.PlaybackChapter
import kotlinx.coroutines.flow.StateFlow

enum class EnginePlaybackState {
    IDLE,
    BUFFERING,
    READY,
    ENDED,
}

enum class PlaybackFailure {
    TRACK,
    FILE_ACCESS,
    DECODER,
    UNKNOWN,
}

data class EngineState(
    val isPlaying: Boolean = false,
    val playbackState: EnginePlaybackState = EnginePlaybackState.IDLE,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val error: PlaybackFailure? = null,
    val trackRevision: Long = 0,
    /** Chapters of the current file, reset with each new media; empty when it has none. */
    val chapters: List<PlaybackChapter> = emptyList(),
    val isSeekable: Boolean = false,
)

data class EngineTrackInfo(
    val id: String,
    val label: String,
    val isSelected: Boolean,
    /** ISO 639 code as reported by the container, when present. */
    val language: String? = null,
    val codec: String? = null,
    val channels: Int? = null,
    val sampleRateHz: Int? = null,
    /** True for a sidecar subtitle file loaded next to the video. */
    val isExternal: Boolean = false,
)

data class EngineVideoInfo(
    val codec: String?,
    val width: Int,
    val height: Int,
    val frameRate: Float?,
)

enum class AspectMode {
    FIT,
    FILL,
    ZOOM,
}

// Video engine interface.
interface LionPlayerEngine {

    // Playback state.
    val state: StateFlow<EngineState>

    // Engine type.
    val engineType: EngineType

    /**
     * Loads media that starts at [startPositionMs]. Starting there directly avoids playing the
     * opening moments and then seeking away, which cut the audio and stuttered on resume.
     */
    suspend fun setMedia(uri: Uri, subtitleUri: Uri?, startPositionMs: Long = 0L)

    /** Replaces the sidecar at the current position, preparing a paused frame when needed. */
    suspend fun replaceSidecar(uri: Uri, subtitleUri: Uri, positionMs: Long, paused: Boolean) {
        setMedia(uri, subtitleUri, positionMs)
    }

    /**
     * Audio language (ISO 639) to pick when the next media is loaded, so the first selection is
     * already the right one and the defaults applied later do not switch tracks mid-playback.
     */
    fun setPreferredAudioLanguage(language: String?) {}

    fun play()

    fun pause()

    fun seekTo(positionMs: Long)

    // Audio tracks.
    fun getAudioTracks(): List<EngineTrackInfo>

    // Select audio track.
    fun selectAudioTrack(id: String)

    // Subtitle tracks.
    fun getSubtitleTracks(): List<EngineTrackInfo>

    // Reset tracks.
    fun resetToDefaultTrackSelection()

    // Select subtitle track.
    fun selectSubtitleTrack(id: String?)

    // Attach to view.
    fun attachToView(container: ViewGroup)

    /**
     * The hosting screen stopped (false) or started again (true). Engines whose video output does
     * not survive the surface being destroyed release and rebuild it here.
     */
    fun setHostVisible(visible: Boolean) {}

    // Current position.
    val currentPositionMs: Long

    // Duration.
    val durationMs: Long

    // Stop playback.
    fun stop()

    // Speed and picture, kept across media changes by each engine.
    fun setPlaybackSpeed(speed: Float) {}

    fun setAspectMode(mode: AspectMode) {}

    // Subtitle style; each engine supports a different subset at runtime.
    val supportsSubtitleDelay: Boolean
        get() = false

    fun setAudioDelay(delayMs: Long) {}

    fun setSubtitleDelay(delayMs: Long) {}

    val supportsSubtitleScale: Boolean
        get() = false

    fun setSubtitleScale(scale: Float) {}

    val supportsSubtitlePosition: Boolean
        get() = false

    /** Raises (positive) or lowers (negative) subtitles by [steps] of [SubtitleLayout.STEP]. */
    fun setSubtitlePosition(steps: Float) {}

    /** Lowest unobstructed caption edge in window pixels, or null without a footer. */
    fun setSubtitleLimit(windowY: Float?) {}

    fun minimumSubtitlePosition(): Float = SubtitleLayout.minimumPosition(engineType)

    /** Reports subtitle text and the horizontal navigation area in window coordinates. */
    fun testSubtitleTouch(windowX: Float, windowY: Float, onResult: (SubtitleHit?) -> Unit) =
        onResult(null)

    /** A null result delegates to the independent subtitle reader. */
    fun indexedDialogue(uri: Uri, track: Int, timeMs: Long, step: DialogueStep): Long? = null

    /** Time on the subtitle timeline, before applying the user's delay. */
    val visibleSubtitleStartMs: Long?
        get() = null

    val subtitleSlide: SubtitleSlide?
        get() = null

    /** Temporarily hides subtitles (e.g. behind the paused card) without changing the track. */
    fun setSubtitlesHidden(hidden: Boolean) {}

    // Details of the playing video stream, when the engine exposes them.
    fun getVideoInfo(): EngineVideoInfo? = null

    // Release resources.
    fun release()
}
