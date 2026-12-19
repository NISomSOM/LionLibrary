package com.singam.lionlibrary.presentation.player.engine

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.CaptioningManager
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.core.content.res.ResourcesCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.metadata.Chapter
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.singam.lionlibrary.R
import com.singam.lionlibrary.domain.model.EngineType
import com.singam.lionlibrary.domain.model.PlaybackChapter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

// ExoPlayer implementation.
@OptIn(UnstableApi::class)
class ExoPlayerEngine(
    context: Context,
    private val subtitleStyle: SubtitleStyle = SubtitleStyle.MOVIES_AND_TV,
) : LionPlayerEngine {
    private val appContext: Context = context.applicationContext

    override val engineType: EngineType = EngineType.EXOPLAYER

    private val _state = MutableStateFlow(EngineState())
    override val state: StateFlow<EngineState> = _state.asStateFlow()
    private var released = false
    private var attachedView: PlayerView? = null
    override var subtitleSlide: SubtitleSlide? = null
        private set

    private var subtitlesHidden = false
    private var aspectMode = AspectMode.FIT
    private var subtitleScale = 1f
    private var subtitlePosition = 0f
    private val subtitleLift = SubtitleLift { px ->
        // Media3 applies bottom padding only to cues without an authored line.
        attachedView?.subtitleView?.let { view ->
            if (view.height > 0)
                view.setBottomPaddingFraction(
                    SubtitleLayout.BASE_BOTTOM_FRACTION + px / view.height
                )
        }
    }
    private val captionLayoutListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
        applySubtitlePosition()
    }
    private var videoFrame: AspectRatioFrameLayout? = null
    private val subtitleLayoutListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
        updateSubtitleFrame()
    }

    private val renderersFactory = DelayableRenderersFactory(context, subtitleStyle)

    private val dialogueIndex = MatroskaDialogueIndex()

    val exoPlayer: ExoPlayer =
        ExoPlayer.Builder(
                context,
                renderersFactory.apply {
                    setEnableDecoderFallback(true)
                    // Prefer platform decoders, then use the bundled FFmpeg audio renderer.
                    setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
                },
            )
            .setMediaSourceFactory(DefaultMediaSourceFactory(context, dialogueIndex))
            // Movie audio attributes for the AudioTrack. Focus stays with PlaybackAudioFocus.
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                false,
            )
            .build()
            .apply {
                trackSelectionParameters =
                    trackSelectionParameters
                        .buildUpon()
                        .setPreferredTextLanguage("en")
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        .build()

                addListener(
                    object : Player.Listener {
                        override fun onCues(cueGroup: CueGroup) {
                            if (cueGroup.cues.isNotEmpty()) subtitleSlide?.cueReady()
                        }

                        override fun onTracksChanged(tracks: Tracks) {
                            val chapters = chapters(tracks)
                            _state.update {
                                it.copy(trackRevision = it.trackRevision + 1, chapters = chapters)
                            }
                        }

                        override fun onIsPlayingChanged(isPlaying: Boolean) {
                            _state.update { it.copy(isPlaying = isPlayingOrSeeking()) }
                        }

                        override fun onPlaybackStateChanged(playbackState: Int) {
                            val enginePlaybackState =
                                when (playbackState) {
                                    Player.STATE_IDLE -> EnginePlaybackState.IDLE
                                    Player.STATE_BUFFERING -> EnginePlaybackState.BUFFERING
                                    Player.STATE_READY -> EnginePlaybackState.READY
                                    Player.STATE_ENDED -> EnginePlaybackState.ENDED
                                    else -> EnginePlaybackState.IDLE
                                }
                            _state.update {
                                it.copy(
                                    playbackState = enginePlaybackState,
                                    isPlaying = isPlayingOrSeeking(),
                                )
                            }
                            if (playbackState == Player.STATE_READY) {
                                _state.update {
                                    it.copy(
                                        durationMs = this@apply.duration.coerceAtLeast(0L),
                                        isSeekable = isCurrentMediaItemSeekable,
                                    )
                                }
                            }
                        }

                        override fun onPlayerError(error: PlaybackException) {
                            val failure =
                                when (error.errorCode) {
                                    PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
                                    PlaybackException.ERROR_CODE_IO_NO_PERMISSION ->
                                        PlaybackFailure.FILE_ACCESS
                                    PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED,
                                    PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED ->
                                        PlaybackFailure.TRACK
                                    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                                    PlaybackException.ERROR_CODE_DECODING_FAILED ->
                                        PlaybackFailure.DECODER
                                    else -> PlaybackFailure.UNKNOWN
                                }
                            _state.update { it.copy(isPlaying = false, error = failure) }
                        }
                    }
                )
            }

    override suspend fun setMedia(uri: Uri, subtitleUri: Uri?, startPositionMs: Long) {
        prepareInput(uri, subtitleUri, startPositionMs, subtitleLanguage = "en")
    }

    override suspend fun replaceSidecar(
        uri: Uri,
        subtitleUri: Uri,
        positionMs: Long,
        paused: Boolean,
    ) {
        prepareInput(uri, subtitleUri, positionMs, subtitleLanguage = null)
    }

    private fun prepareInput(
        uri: Uri,
        subtitleUri: Uri?,
        startPositionMs: Long,
        subtitleLanguage: String?,
    ) {
        _state.value = EngineState(playbackState = EnginePlaybackState.BUFFERING)
        val mediaItemBuilder = MediaItem.Builder().setUri(uri)

        if (subtitleUri != null) {
            val subtitleConfig =
                MediaItem.SubtitleConfiguration.Builder(subtitleUri)
                    .setMimeType(subtitleMime(subtitleUri))
                    .setId(SIDECAR_SUBTITLE_ID)
                    .setLanguage(subtitleLanguage)
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()
            mediaItemBuilder.setSubtitleConfigurations(listOf(subtitleConfig))
        }

        // Starting at the resume point: no decode of the opening seconds and no seek afterwards.
        exoPlayer.setMediaItem(mediaItemBuilder.build(), startPositionMs.coerceAtLeast(0L))
        exoPlayer.prepare()
    }

    /**
     * Playing as the viewer sees it: a seek briefly rebuffers with playWhenReady still set, and
     * reporting that as a pause flashed the Play icon on every seek.
     */
    private fun Player.isPlayingOrSeeking(): Boolean =
        isPlaying || (playWhenReady && playbackState == Player.STATE_BUFFERING)

    override fun setPreferredAudioLanguage(language: String?) {
        if (released) return
        exoPlayer.trackSelectionParameters =
            exoPlayer.trackSelectionParameters
                .buildUpon()
                .setPreferredAudioLanguage(language)
                .build()
    }

    override fun play() {
        exoPlayer.play()
    }

    override fun pause() {
        exoPlayer.pause()
    }

    override fun seekTo(positionMs: Long) {
        exoPlayer.seekTo(positionMs)
    }

    override fun getAudioTracks(): List<EngineTrackInfo> {
        val tracks = exoPlayer.currentTracks
        val result = mutableListOf<EngineTrackInfo>()
        tracks.groups
            .filter { it.type == C.TRACK_TYPE_AUDIO }
            .forEach { group ->
                for (i in 0 until group.length) {
                    val format = group.getTrackFormat(i)
                    val isSelected = group.isTrackSelected(i)
                    result.add(
                        EngineTrackInfo(
                            id = "${group.mediaTrackGroup.id}_$i",
                            label =
                                trackLabel(
                                    format,
                                    appContext.getString(
                                        R.string.player_audio_track_fallback,
                                        result.size + 1,
                                    ),
                                ),
                            isSelected = isSelected,
                            language = format.language?.takeIf { it.isNotBlank() && it != "und" },
                            codec = PlayerCodecNames.fromMime(format.sampleMimeType),
                            channels = format.channelCount.takeIf { it > 0 },
                            sampleRateHz = format.sampleRate.takeIf { it > 0 },
                        )
                    )
                }
            }
        return result
    }

    override fun selectAudioTrack(id: String) {
        val tracks = exoPlayer.currentTracks
        tracks.groups
            .filter { it.type == C.TRACK_TYPE_AUDIO }
            .forEach { group ->
                for (i in 0 until group.length) {
                    val trackId = "${group.mediaTrackGroup.id}_$i"
                    if (trackId == id) {
                        exoPlayer.trackSelectionParameters =
                            exoPlayer.trackSelectionParameters
                                .buildUpon()
                                .setOverrideForType(
                                    TrackSelectionOverride(group.mediaTrackGroup, i)
                                )
                                .build()
                        return
                    }
                }
            }
    }

    override fun getSubtitleTracks(): List<EngineTrackInfo> {
        val tracks = exoPlayer.currentTracks
        val isDisabled =
            exoPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)
        val result = mutableListOf<EngineTrackInfo>()
        tracks.groups
            .filter { it.type == C.TRACK_TYPE_TEXT }
            .forEach { group ->
                for (i in 0 until group.length) {
                    val format = group.getTrackFormat(i)
                    val isSelected = group.isTrackSelected(i) && !isDisabled
                    result.add(
                        EngineTrackInfo(
                            id = "${group.mediaTrackGroup.id}_$i",
                            label =
                                trackLabel(
                                    format,
                                    appContext.getString(
                                        R.string.player_subtitle_track_fallback,
                                        result.size + 1,
                                    ),
                                ),
                            isSelected = isSelected,
                            language = format.language?.takeIf { it.isNotBlank() && it != "und" },
                            codec = PlayerCodecNames.fromMime(format.sampleMimeType),
                            isExternal = format.id?.endsWith(SIDECAR_SUBTITLE_ID) == true,
                        )
                    )
                }
            }
        return result
    }

    override fun resetToDefaultTrackSelection() {
        exoPlayer.trackSelectionParameters =
            exoPlayer.trackSelectionParameters
                .buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                .build()
    }

    override fun selectSubtitleTrack(id: String?) {
        if (id == null) {
            exoPlayer.trackSelectionParameters =
                exoPlayer.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build()
            return
        }
        val tracks = exoPlayer.currentTracks
        tracks.groups
            .filter { it.type == C.TRACK_TYPE_TEXT }
            .forEach { group ->
                for (i in 0 until group.length) {
                    val trackId = "${group.mediaTrackGroup.id}_$i"
                    if (trackId == id) {
                        exoPlayer.trackSelectionParameters =
                            exoPlayer.trackSelectionParameters
                                .buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                .setOverrideForType(
                                    TrackSelectionOverride(group.mediaTrackGroup, i)
                                )
                                .build()
                        return
                    }
                }
            }
    }

    override fun attachToView(container: ViewGroup) {
        if (released) return
        val playerView = container as PlayerView
        if (attachedView === playerView) return
        detachView()
        attachedView = playerView
        videoFrame = playerView.findViewById(androidx.media3.ui.R.id.exo_content_frame)
        playerView.subtitleView?.apply {
            val typeface =
                ResourcesCompat.getFont(context, subtitleStyle.fontResource)
                    ?: Typeface.DEFAULT_BOLD
            setStyle(
                CaptionStyleCompat(
                    Color.WHITE,
                    Color.TRANSPARENT,
                    Color.TRANSPARENT,
                    CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                    Color.BLACK,
                    typeface,
                )
            )
            setApplyEmbeddedFontSizes(false)
            setBottomPaddingFraction(SubtitleLayout.BASE_BOTTOM_FRACTION)
            addOnLayoutChangeListener(captionLayoutListener)
            val frame = videoFrame
            if (frame != null && parent === frame) {
                // Keep the cue layout aligned with the picture while drawing in the full player.
                frame.removeView(this)
                playerView.addView(this, playerView.indexOfChild(frame) + 1, layoutParams)
            }
        }
        subtitleSlide = playerView.subtitleView?.let(::SubtitleSlide)
        playerView.player = exoPlayer
        videoFrame?.addOnLayoutChangeListener(subtitleLayoutListener)
        applyAspectMode()
        updateSubtitleFrame()
        applySubtitlesHidden()
    }

    override fun setSubtitlesHidden(hidden: Boolean) {
        if (hidden) subtitleSlide?.reset()
        subtitlesHidden = hidden
        applySubtitlesHidden()
    }

    private fun applySubtitlesHidden() {
        attachedView?.subtitleView?.visibility =
            if (subtitlesHidden) View.INVISIBLE else View.VISIBLE
    }

    override fun setPlaybackSpeed(speed: Float) {
        if (!released) exoPlayer.setPlaybackSpeed(speed)
    }

    override fun setAspectMode(mode: AspectMode) {
        aspectMode = mode
        applyAspectMode()
    }

    override val supportsSubtitleScale = true

    override val supportsSubtitleDelay = true

    override val supportsSubtitlePosition = true

    override fun setSubtitlePosition(steps: Float) {
        subtitlePosition = steps
        applySubtitlePosition()
    }

    override fun minimumSubtitlePosition(): Float {
        val frame = videoFrame ?: return super.minimumSubtitlePosition()
        val belowVideo = (attachedView?.height ?: 0) - frame.bottom
        return super.minimumSubtitlePosition() -
            SubtitleLayout.letterboxSteps(frame.height, belowVideo)
    }

    override fun indexedDialogue(uri: Uri, track: Int, timeMs: Long, step: DialogueStep): Long? =
        dialogueIndex.adjacent(uri, track, timeMs, step)

    override val visibleSubtitleStartMs: Long?
        get() {
            val group = exoPlayer.currentCues
            if (group.cues.isEmpty() || group.presentationTimeUs < 0) return null
            return group.presentationTimeUs / 1000
        }

    override fun testSubtitleTouch(
        windowX: Float,
        windowY: Float,
        onResult: (SubtitleHit?) -> Unit,
    ) {
        val view = attachedView?.subtitleView
        if (
            view == null ||
                released ||
                subtitlesHidden ||
                !exoPlayer.currentTracks.isTypeSelected(C.TRACK_TYPE_TEXT)
        ) {
            onResult(null)
            return
        }
        val inGap = exoPlayer.currentCues.cues.isEmpty()
        onResult(
            when {
                !inGap && view.hitsSubtitle(windowX, windowY) -> SubtitleHit(view.height)
                view.inSubtitleBand(windowX, windowY, subtitleScale, subtitleLift.pixels) ->
                    SubtitleHit(inGap = inGap)
                else -> null
            }
        )
    }

    override fun setAudioDelay(delayMs: Long) {
        if (!released) renderersFactory.audioDelayUs = delayMs * 1_000
    }

    override fun setSubtitleDelay(delayMs: Long) {
        if (released) return
        renderersFactory.textRenderers.forEach { it.delayUs = delayMs * 1_000 }
    }

    override fun setSubtitleScale(scale: Float) {
        subtitleScale = scale
        applySubtitleScale()
    }

    override fun getVideoInfo(): EngineVideoInfo? {
        if (released) return null
        val format = exoPlayer.videoFormat ?: return null
        return EngineVideoInfo(
            codec = PlayerCodecNames.fromMime(format.sampleMimeType),
            width = format.width.coerceAtLeast(0),
            height = format.height.coerceAtLeast(0),
            frameRate = format.frameRate.takeIf { it > 0f },
        )
    }

    private fun applyAspectMode() {
        attachedView?.resizeMode =
            when (aspectMode) {
                AspectMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                AspectMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                AspectMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            }
    }

    private fun applySubtitleScale() {
        val view = attachedView ?: return
        val heightPx = minOf(videoFrame?.height ?: 0, view.height)
        val base =
            SubtitleLayout.textSizePx(
                subtitleStyle,
                heightPx,
                view.resources.configuration.smallestScreenWidthDp,
                view.resources.displayMetrics.density,
            )
        val captionScale =
            view.context.getSystemService(CaptioningManager::class.java)?.fontScale ?: 1f
        view.subtitleView?.setFixedTextSize(
            TypedValue.COMPLEX_UNIT_PX,
            base * captionScale * subtitleScale,
        )
    }

    override fun setSubtitleLimit(windowY: Float?) {
        subtitleLift.limit = windowY
        applySubtitlePosition()
    }

    private fun applySubtitlePosition() {
        attachedView?.subtitleView?.let { view ->
            view.translationY =
                SubtitleLayout.translationY(
                    subtitlePosition.coerceAtLeast(minimumSubtitlePosition()),
                    videoFrame?.height ?: view.height,
                )
            subtitleLift.update(view, view.translationY)
        }
    }

    private fun updateSubtitleFrame() {
        val view = attachedView?.subtitleView ?: return
        val frame = videoFrame
        if (frame != null && frame.width > 0 && frame.height > 0) {
            val params = view.layoutParams as FrameLayout.LayoutParams
            if (
                params.width != frame.width ||
                    params.height != frame.height ||
                    params.gravity != Gravity.CENTER
            ) {
                view.layoutParams =
                    FrameLayout.LayoutParams(frame.width, frame.height, Gravity.CENTER)
                // Re-measure the subtitle sibling after the video frame's current layout pass.
                view.post { view.requestLayout() }
            }
        }
        applySubtitleScale()
        applySubtitlePosition()
    }

    private fun detachView() {
        attachedView?.subtitleView?.removeOnLayoutChangeListener(captionLayoutListener)
        subtitleLift.reset()
        subtitleSlide?.reset()
        subtitleSlide = null
        videoFrame?.removeOnLayoutChangeListener(subtitleLayoutListener)
        videoFrame = null
        attachedView?.player = null
        attachedView = null
    }

    override fun release() {
        if (released) return
        released = true
        detachView()
        exoPlayer.release()
    }

    // Current position.
    override val currentPositionMs: Long
        get() = exoPlayer.currentPosition

    // Duration.
    override val durationMs: Long
        get() = exoPlayer.duration.coerceAtLeast(0L)

    // Stop playback.
    override fun stop() = exoPlayer.stop()

    /**
     * Media3 attaches MKV chapters and MP4 Nero/QuickTime chapters to the track formats' metadata;
     * every track repeats them, so duplicates are removed. A missing end becomes null.
     */
    private fun chapters(tracks: Tracks): List<PlaybackChapter> =
        tracks.groups
            .flatMap { group ->
                (0 until group.length).mapNotNull { group.getTrackFormat(it).metadata }
            }
            .flatMap { metadata -> metadata.getEntriesOfType(Chapter::class.java) }
            .filterNot { it.isHidden }
            .map { chapter ->
                PlaybackChapter(
                    startMs = chapter.startTimeMs.coerceAtLeast(0),
                    endMs =
                        chapter.endTimeMs.takeIf {
                            it != C.TIME_UNSET && it > chapter.startTimeMs
                        },
                    title = chapter.title?.value,
                )
            }
            .distinct()
            .sortedBy { it.startMs }

    private fun trackLabel(format: Format, fallback: String): String =
        listOfNotNull(
                format.label?.takeIf { it.isNotBlank() },
                format.language?.takeIf { it.isNotBlank() },
            )
            .distinct()
            .joinToString(" · ")
            .ifBlank { fallback }

    private companion object {
        const val SIDECAR_SUBTITLE_ID = "lion-sidecar"
    }
}
