package com.singam.lionlibrary.presentation.player.engine

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.system.Os
import android.system.OsConstants
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import com.singam.lionlibrary.R
import com.singam.lionlibrary.domain.model.EngineType
import com.singam.lionlibrary.domain.model.PlaybackChapter
import java.io.File
import java.io.FileNotFoundException
import java.util.Locale
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.videolan.R as VlcR
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.interfaces.IMedia
import org.videolan.libvlc.interfaces.IVLCVout
import org.videolan.libvlc.util.VLCVideoLayout

/** Native/view operations are main-thread owned; SAF preparation runs on IO. */
class LibVlcPlayerEngine(
    private val context: Context,
    subtitleStyle: SubtitleStyle = SubtitleStyle.MOVIES_AND_TV,
) : LionPlayerEngine {
    override val engineType = EngineType.LIBVLC
    private val mutableState = MutableStateFlow(EngineState())
    override val state = mutableState.asStateFlow()
    private val libVLC = LibVlcProvider.getSharedInstance(context, subtitleStyle)
    private val mediaPlayer = MediaPlayer(libVLC)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val commands = PendingPlayback(SystemClock::uptimeMillis)
    private var surfaceReady = false
    private var mediaLoaded = false
    private var chaptersRead = false
    override var subtitleSlide: SubtitleSlide? = null
        private set

    private var subtitlesHidden = false
    private var subtitleScale = 1f
    private var subtitlePosition = 0f
    private var hasSubRipDialogue = false
    private var subtitleSurface: SurfaceView? = null
    private var subtitleBaseY = 0f
    private var subtitleBottom = 1f - SubtitleLayout.BASE_BOTTOM_FRACTION
    private var samplingBottom = false
    private val subtitleLift = SubtitleLift { px ->
        if (!subtitlesHidden) subtitleSurface?.translationY = subtitleBaseY - px
    }
    private val subtitleLayoutListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
        applySubtitleLayout()
    }
    private val dispatchSeek = Runnable { applyPendingSeek() }
    private var released = false
    private var currentLayout: VLCVideoLayout? = null
    // While the host is stopped the views are detached; this is the layout to reattach on start.
    private var hostStopped = false
    private var stoppedLayout: VLCVideoLayout? = null
    private var resumePositionMs: Long? = null
    private var prerolling = false
    private var prerollBuffered = false
    private var prerollPaused = false
    private var selectedAudioId: Int? = null
    private var selectedSubtitleId: Int? = null
    private var restoreSubtitleOff = false
    private var preferredAudioLanguage: String? = null
    private var pendingMedia: PreparedMedia? = null
    private var activeMedia: PreparedMedia? = null
    private var mediaGeneration = 0L
    private var playbackSpeed = 1f
    private var aspectMode = AspectMode.FIT
    private var audioDelayMs = 0L
    private var subtitleDelayMs = 0L

    private val surfaceCallback =
        object : IVLCVout.Callback {
            override fun onSurfacesCreated(vlcVout: IVLCVout) {
                mainHandler.post {
                    if (!released && !hostStopped && vlcVout.areViewsAttached()) {
                        surfaceReady = true
                        if (resumePositionMs != null) restoreInput() else loadPreparedMedia()
                    }
                }
            }

            override fun onSurfacesDestroyed(vlcVout: IVLCVout) {
                mainHandler.post { surfaceReady = false }
            }
        }

    init {
        mediaPlayer.vlcVout.addCallback(surfaceCallback)
    }

    private fun listenForEvents() {
        val generation = mediaGeneration
        // libVLC dispatches Java events on the main looper. Clear listener before release.
        mediaPlayer.setEventListener { event ->
            if (!released && mediaLoaded && generation == mediaGeneration) {
                when (event.type) {
                    MediaPlayer.Event.Playing -> {
                        if (prerolling) return@setEventListener
                        if (!commands.playRequested && mediaPlayer.isPlaying) mediaPlayer.pause()
                        mutableState.update {
                            it.copy(
                                isPlaying = commands.playRequested,
                                playbackState = EnginePlaybackState.READY,
                                error = null,
                            )
                        }
                        applyPendingSeek()
                        applyPlaybackOptions()
                        updateSubtitleBaseline()
                        if (mediaPlayer.isSeekable) readChapters()
                    }
                    MediaPlayer.Event.SeekableChanged ->
                        if (event.seekable) {
                            applyPendingSeek()
                            readChapters()
                        }
                    MediaPlayer.Event.Paused -> {
                        mutableState.update { it.copy(isPlaying = false) }
                        if (prerolling) {
                            prerollPaused = true
                            finishPreroll()
                        }
                    }
                    MediaPlayer.Event.Stopped ->
                        mutableState.update {
                            it.copy(isPlaying = false, playbackState = EnginePlaybackState.IDLE)
                        }
                    MediaPlayer.Event.EndReached -> {
                        commands.pause()
                        mutableState.update {
                            it.copy(isPlaying = false, playbackState = EnginePlaybackState.ENDED)
                        }
                    }
                    MediaPlayer.Event.EncounteredError -> {
                        commands.pause()
                        mutableState.update {
                            it.copy(
                                isPlaying = false,
                                playbackState = EnginePlaybackState.IDLE,
                                error = PlaybackFailure.UNKNOWN,
                            )
                        }
                    }
                    MediaPlayer.Event.Opening ->
                        mutableState.update {
                            it.copy(playbackState = EnginePlaybackState.BUFFERING)
                        }
                    MediaPlayer.Event.Buffering -> {
                        mutableState.update {
                            it.copy(
                                playbackState =
                                    if (event.buffering < 100f) EnginePlaybackState.BUFFERING
                                    else EnginePlaybackState.READY
                            )
                        }
                        if (prerolling && event.buffering >= 100f) {
                            prerollBuffered = true
                            finishPreroll()
                        }
                    }
                    MediaPlayer.Event.TimeChanged -> {
                        sampleSubtitleBottom()
                        mutableState.update {
                            it.copy(
                                currentPositionMs = event.timeChanged.coerceAtLeast(0),
                                durationMs =
                                    mediaPlayer.length.takeIf { ms -> ms > 0 } ?: it.durationMs,
                            )
                        }
                    }
                    MediaPlayer.Event.LengthChanged ->
                        if (event.lengthChanged > 0)
                            mutableState.update {
                                it.copy(durationMs = event.lengthChanged)
                            }
                    MediaPlayer.Event.ESAdded,
                    MediaPlayer.Event.ESDeleted -> {
                        mutableState.update {
                            it.copy(trackRevision = it.trackRevision + 1)
                        }
                        updateSubtitleBaseline()
                    }
                    MediaPlayer.Event.ESSelected -> {
                        if (restoreSubtitleOff && mediaPlayer.spuTrack >= 0)
                            mediaPlayer.spuTrack = -1
                        updateSubtitleBaseline()
                    }
                }
            }
        }
    }

    override suspend fun setMedia(uri: Uri, subtitleUri: Uri?, startPositionMs: Long) {
        setInput(uri, subtitleUri, startPositionMs, startPaused = false)
    }

    override suspend fun replaceSidecar(
        uri: Uri,
        subtitleUri: Uri,
        positionMs: Long,
        paused: Boolean,
    ) {
        setInput(uri, subtitleUri, positionMs, startPaused = paused)
    }

    private suspend fun setInput(
        uri: Uri,
        subtitleUri: Uri?,
        startPositionMs: Long,
        startPaused: Boolean,
    ) {
        check(!released)
        stop()
        val generation = mediaGeneration
        mutableState.update { EngineState(playbackState = EnginePlaybackState.BUFFERING) }
        var prepared: PreparedMedia? = null
        try {
            // Assign inside IO so cancellation on dispatcher return cannot lose owned resources.
            val language = preferredAudioLanguage
            withContext(Dispatchers.IO) {
                prepared = prepareMedia(uri, subtitleUri, startPositionMs, language, startPaused)
            }
            currentCoroutineContext().ensureActive()
            if (released || generation != mediaGeneration) return
            pendingMedia = prepared
            prepared = null
            loadPreparedMedia()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            if (!released && generation == mediaGeneration)
                mutableState.update {
                    it.copy(
                        error = PlaybackFailure.FILE_ACCESS,
                        playbackState = EnginePlaybackState.IDLE,
                    )
                }
        } finally {
            withContext(NonCancellable + Dispatchers.IO) { prepared?.close() }
        }
    }

    override fun setPreferredAudioLanguage(language: String?) {
        preferredAudioLanguage = language?.takeIf { it.isNotBlank() }
    }

    override fun play() {
        if (released) return
        commands.play()
        if (mediaLoaded && surfaceReady && !hostStopped && !prerolling && !mediaPlayer.isPlaying)
            mediaPlayer.play()
    }

    override fun pause() {
        if (released) return
        val wasRequested = commands.playRequested
        commands.pause()
        if (mediaLoaded && wasRequested && mediaPlayer.isPlaying) mediaPlayer.pause()
    }

    override fun seekTo(positionMs: Long) {
        if (released) return
        commands.seek(positionMs)
        mainHandler.removeCallbacks(dispatchSeek)
        val delayMs = if (subtitleSlide?.awaitingCue == true) 0L else commands.seekDelayMs()
        if (delayMs == 0L) applyPendingSeek() else mainHandler.postDelayed(dispatchSeek, delayMs)
    }

    private fun applyPendingSeek() {
        if (!mediaLoaded || prerolling || hostStopped) return
        commands.positionWhenSeekable(mediaPlayer.isSeekable)?.let { mediaPlayer.time = it }
    }

    override fun getAudioTracks(): List<EngineTrackInfo> {
        if (!mediaLoaded) return emptyList()
        val tracks = mediaPlayer.audioTracks ?: return emptyList()
        val selectedId = mediaPlayer.audioTrack
        val details = mediaTracks()
        return tracks.mapNotNull { track ->
            if (track.id < 0) return@mapNotNull null
            val detail = details[track.id] as? IMedia.AudioTrack
            EngineTrackInfo(
                id = track.id.toString(),
                label = track.name?.takeIf { it.isNotBlank() } ?: "Audio ${track.id}",
                isSelected = track.id == selectedId,
                language = detail?.language?.takeIf { it.isNotBlank() && it != "und" },
                codec = PlayerCodecNames.fromFourcc(detail?.codec),
                channels = detail?.channels?.takeIf { it > 0 },
                sampleRateHz = detail?.rate?.takeIf { it > 0 },
            )
        }
    }

    override fun selectAudioTrack(id: String) {
        val track = id.toIntOrNull() ?: return
        selectedAudioId = track
        if (mediaLoaded && mediaPlayer.audioTrack != track) mediaPlayer.audioTrack = track
    }

    override fun getSubtitleTracks(): List<EngineTrackInfo> {
        if (!mediaLoaded) return emptyList()
        val tracks = mediaPlayer.spuTracks ?: return emptyList()
        val selectedId = mediaPlayer.spuTrack
        val details = mediaTracks()
        val hasSidecar = activeMedia?.subtitleUri != null
        // VLC can report a slave as an elementary stream. Its name/language then includes the
        // generated cache filename, which lets us distinguish it from embedded subtitles.
        val sidecarToken = activeMedia?.subtitleFile?.nameWithoutExtension?.substringAfterLast('_')
        return tracks.mapNotNull { track ->
            if (track.id < 0) return@mapNotNull null
            val detail = details[track.id] as? IMedia.SubtitleTrack
            val namedSidecar =
                sidecarToken != null &&
                    (detail?.language?.endsWith(sidecarToken) == true ||
                        track.name?.contains(sidecarToken) == true)
            EngineTrackInfo(
                id = track.id.toString(),
                label =
                    track.name?.takeIf { it.isNotBlank() && !namedSidecar }
                        ?: context.getString(R.string.player_subtitle_track_fallback, track.id),
                isSelected = track.id == selectedId,
                language =
                    detail?.language?.takeIf { it.isNotBlank() && it != "und" && !namedSidecar },
                codec = PlayerCodecNames.fromFourcc(detail?.codec),
                isExternal = hasSidecar && (detail == null || namedSidecar),
            )
        }
    }

    override fun resetToDefaultTrackSelection() {}

    override fun selectSubtitleTrack(id: String?) {
        val track = id?.toIntOrNull() ?: -1
        selectedSubtitleId = track
        restoreSubtitleOff = track == -1
        if (mediaLoaded) {
            if (mediaPlayer.spuTrack != track) mediaPlayer.spuTrack = track
            updateSubtitleBaseline(track)
        }
    }

    override fun setSubtitlesHidden(hidden: Boolean) {
        if (hidden) subtitleSlide?.reset()
        subtitlesHidden = hidden
        applySubtitleLayout()
    }

    override val supportsSubtitleScale = true

    override val supportsSubtitlePosition = true

    override fun setSubtitleScale(scale: Float) {
        subtitleScale = scale
        applySubtitleLayout()
    }

    override fun setSubtitlePosition(steps: Float) {
        subtitlePosition = steps
        applySubtitleLayout()
    }

    override fun testSubtitleTouch(
        windowX: Float,
        windowY: Float,
        onResult: (SubtitleHit?) -> Unit,
    ) {
        val surface = subtitleSurface
        if (
            surface == null ||
                released ||
                subtitlesHidden ||
                !mediaLoaded ||
                mediaPlayer.spuTrack < 0
        ) {
            onResult(null)
        } else {
            surface.testSubtitlePixels(windowX, windowY, mainHandler, onResult)
        }
    }

    override fun setSubtitleLimit(windowY: Float?) {
        subtitleLift.limit = windowY
        if (windowY == null) subtitleBottom = 1f - SubtitleLayout.BASE_BOTTOM_FRACTION
        applySubtitleLayout()
    }

    // VLC provides no cue positions. Sample only its transparent subtitle surface, while
    // controls are visible, at the existing playback ticks rather than on every frame.
    private fun sampleSubtitleBottom() {
        val surface = subtitleSurface ?: return
        if (
            subtitleLift.limit == null ||
                subtitlesHidden ||
                samplingBottom ||
                !mediaLoaded ||
                mediaPlayer.spuTrack < 0 ||
                !surface.holder.surface.isValid
        )
            return
        samplingBottom = true
        surface.readSubtitleBottom(mainHandler) { fraction ->
            samplingBottom = false
            if (surface === subtitleSurface && subtitleLift.limit != null && !subtitlesHidden) {
                subtitleBottom = fraction ?: (1f - SubtitleLayout.BASE_BOTTOM_FRACTION)
                subtitleLift.update(surface, subtitleBaseY, subtitleBottom)
            }
        }
    }

    private fun applySubtitleLayout() {
        val surface = subtitleSurface ?: return
        // Moving the layer off-screen keeps its Surface alive and the current SPU cue decoded.
        surface.pivotX = surface.width / 2f
        surface.pivotY = surface.height / 2f
        surface.scaleX = subtitleScale
        surface.scaleY = subtitleScale
        val baseline = if (hasSubRipDialogue) SubtitleLayout.VLC_SRT_BOTTOM_OFFSET_STEPS else 0f
        subtitleBaseY = SubtitleLayout.translationY(subtitlePosition + baseline, surface.height)
        if (subtitlesHidden) {
            surface.translationY = (surface.height + (currentLayout?.height ?: 0)) * 2f
        } else {
            surface.translationY = subtitleBaseY - subtitleLift.pixels
            subtitleLift.update(surface, subtitleBaseY, subtitleBottom)
            sampleSubtitleBottom()
        }
    }

    private fun updateSubtitleBaseline(selected: Int = mediaPlayer.spuTrack) {
        val track = if (selected >= 0) mediaTracks()[selected] as? IMedia.SubtitleTrack else null
        hasSubRipDialogue =
            selected >= 0 &&
                if (track != null) PlayerCodecNames.fromFourcc(track.codec) == "SRT"
                else activeMedia?.subtitleUri?.endsWith(".srt", ignoreCase = true) == true
        applySubtitleLayout()
    }

    private fun detachViews() {
        subtitleLift.reset()
        subtitleBottom = 1f - SubtitleLayout.BASE_BOTTOM_FRACTION
        subtitleSlide?.reset()
        subtitleSlide = null
        subtitleSurface?.removeOnLayoutChangeListener(subtitleLayoutListener)
        subtitleSurface = null
        mediaPlayer.detachViews()
        surfaceReady = false
    }

    override fun setPlaybackSpeed(speed: Float) {
        if (playbackSpeed == speed) return
        playbackSpeed = speed
        if (!released && mediaLoaded && mediaPlayer.isPlaying && mediaPlayer.rate != speed)
            mediaPlayer.rate = speed
    }

    override fun setAspectMode(mode: AspectMode) {
        aspectMode = mode
        if (!released) mediaPlayer.videoScale = mode.toScaleType()
    }

    override val supportsSubtitleDelay = true

    override fun setAudioDelay(delayMs: Long) {
        audioDelayMs = delayMs
        if (!released && mediaLoaded) mediaPlayer.setAudioDelay(delayMs * 1_000)
    }

    override fun setSubtitleDelay(delayMs: Long) {
        subtitleDelayMs = delayMs
        if (!released && mediaLoaded) mediaPlayer.spuDelay = delayMs * 1_000
    }

    override fun getVideoInfo(): EngineVideoInfo? {
        val video = mediaTracks().values.filterIsInstance<IMedia.VideoTrack>().firstOrNull()
        return video?.let {
            EngineVideoInfo(
                codec = PlayerCodecNames.fromFourcc(it.codec),
                width = it.width.coerceAtLeast(0),
                height = it.height.coerceAtLeast(0),
                frameRate =
                    if (it.frameRateDen > 0 && it.frameRateNum > 0)
                        it.frameRateNum.toFloat() / it.frameRateDen
                    else null,
            )
        }
    }

    /**
     * Chapters of the current title, read once per file after native seekability is known (earlier
     * reads can be empty). Uses this session's own player only; no second Media or player is
     * created.
     */
    private fun readChapters() {
        if (released || !mediaLoaded || chaptersRead) return
        chaptersRead = true
        val chapters =
            mediaPlayer
                .getChapters(-1)
                .orEmpty()
                .filter { it.timeOffset >= 0 }
                .map { chapter ->
                    PlaybackChapter(
                        startMs = chapter.timeOffset,
                        endMs =
                            (chapter.timeOffset + chapter.duration).takeIf {
                                chapter.duration > 0
                            },
                        title = chapter.name,
                    )
                }
                .distinct()
                .sortedBy { it.startMs }
        mutableState.update { it.copy(chapters = chapters, isSeekable = true) }
    }

    /** Elementary streams of the loaded media keyed by ES id, which matches track ids. */
    private fun mediaTracks(): Map<Int, IMedia.Track> {
        if (released || !mediaLoaded) return emptyMap()
        val media = mediaPlayer.media ?: return emptyMap()
        return try {
            (0 until media.trackCount).mapNotNull { media.getTrack(it) }.associateBy { it.id }
        } finally {
            media.release()
        }
    }

    /**
     * Rate and track delays reset with each new input, so they are reapplied on Playing. Playing
     * also fires on every resume from pause; setting an unchanged rate there restarted the audio
     * output (a short dropout), so only differing values are written.
     */
    private fun applyPlaybackOptions() {
        if (mediaPlayer.rate != playbackSpeed) mediaPlayer.rate = playbackSpeed
        val audioUs = audioDelayMs * 1_000
        if (mediaPlayer.audioDelay != audioUs) mediaPlayer.setAudioDelay(audioUs)
        val delayUs = subtitleDelayMs * 1_000
        if (mediaPlayer.spuDelay != delayUs) mediaPlayer.spuDelay = delayUs
    }

    private fun AspectMode.toScaleType() =
        when (this) {
            AspectMode.FIT -> MediaPlayer.ScaleType.SURFACE_BEST_FIT
            AspectMode.FILL -> MediaPlayer.ScaleType.SURFACE_FILL
            AspectMode.ZOOM -> MediaPlayer.ScaleType.SURFACE_FIT_SCREEN
        }

    override fun attachToView(container: ViewGroup) {
        if (released) return
        val layout =
            container as? VLCVideoLayout
                ?: throw IllegalArgumentException("LibVlcPlayerEngine requires a VLCVideoLayout")
        if (hostStopped) {
            stoppedLayout = layout
            return
        }
        if (layout === currentLayout) return
        if (currentLayout != null) detachViews()
        surfaceReady = false
        currentLayout = layout
        // SurfaceView supports direct hardware output. Reattaching never resets position/autoplays.
        mediaPlayer.attachViews(layout, null, true, false)
        subtitleSurface =
            layout.findViewById<SurfaceView>(VlcR.id.surface_subtitles)?.also {
                subtitleSlide = SubtitleSlide(it)
                it.addOnLayoutChangeListener(subtitleLayoutListener)
            }
        applySubtitleLayout()
        mediaPlayer.videoScale = aspectMode.toScaleType()
    }

    override fun setHostVisible(visible: Boolean) {
        if (released || visible == !hostStopped) return
        hostStopped = !visible
        if (!visible) {
            val layout = currentLayout ?: return
            if (mediaLoaded && (mediaPlayer.length > 0 || resumePositionMs != null)) {
                // The old decoder cannot present into the destroyed Surface. Reopen the input
                // at its checkpoint with a fresh decoder and preroll it before accepting Play.
                resumePositionMs = currentPositionMs
                selectedAudioId = mediaPlayer.audioTrack.takeIf { it >= 0 } ?: selectedAudioId
                selectedSubtitleId = mediaPlayer.spuTrack.takeIf { it >= 0 } ?: selectedSubtitleId
                mediaLoaded = false
                prerolling = false
                mediaGeneration++
                mediaPlayer.setEventListener(null)
                mediaPlayer.stop()
                mediaPlayer.media = null
                mutableState.update {
                    it.copy(isPlaying = false, playbackState = EnginePlaybackState.BUFFERING)
                }
            }
            detachViews()
            currentLayout = null
            stoppedLayout = layout
        } else {
            val layout = stoppedLayout ?: return
            stoppedLayout = null
            attachToView(layout)
        }
    }

    private fun restoreInput() {
        if (prerolling) return
        val position = resumePositionMs ?: return
        val prepared = activeMedia ?: return
        try {
            prepared.descriptor?.let { Os.lseek(it.fileDescriptor, 0, OsConstants.SEEK_SET) }
            val media = createMedia(prepared, position)
            try {
                media.addOption(":start-paused")
                selectedAudioId?.let { media.addOption(":audio-track-id=$it") }
                selectedSubtitleId
                    ?.takeIf { it >= 0 }
                    ?.let {
                        media.addOption(":sub-track-id=$it")
                    }
                mediaPlayer.media = media
            } finally {
                media.release()
            }
        } catch (_: Exception) {
            resumePositionMs = null
            mutableState.update {
                it.copy(
                    playbackState = EnginePlaybackState.IDLE,
                    error = PlaybackFailure.FILE_ACCESS,
                )
            }
            return
        }
        mediaLoaded = true
        restoreSubtitleOff = selectedSubtitleId == -1
        listenForEvents()
        startPreroll()
    }

    private fun startPreroll() {
        prerolling = true
        prerollBuffered = false
        prerollPaused = false
        mediaPlayer.play()
    }

    private fun finishPreroll() {
        if (!prerollBuffered || !prerollPaused) return
        prerolling = false
        resumePositionMs = null
        applyPlaybackOptions()
        applyPendingSeek()
        if (commands.playRequested) play()
    }

    override fun release() {
        if (released) return
        released = true
        mediaGeneration++
        commands.reset()
        mediaPlayer.setEventListener(null)
        mainHandler.removeCallbacksAndMessages(null)
        mediaPlayer.vlcVout.removeCallback(surfaceCallback)
        mediaPlayer.stop()
        if (currentLayout != null) detachViews()
        mediaPlayer.release()
        mediaLoaded = false
        surfaceReady = false
        currentLayout = null
        stoppedLayout = null
        closeOwnedMedia()
        // Application-wide LibVLC remains alive.
    }

    override val currentPositionMs: Long
        get() =
            resumePositionMs
                ?: if (!released && mediaLoaded) mediaPlayer.time.coerceAtLeast(0) else 0

    override val durationMs: Long
        get() = if (!released && mediaLoaded) mediaPlayer.length.coerceAtLeast(0) else 0

    private fun stop() {
        if (released) return
        mediaGeneration++
        commands.reset()
        mediaLoaded = false
        mainHandler.removeCallbacks(dispatchSeek)
        resumePositionMs = null
        prerolling = false
        selectedAudioId = null
        selectedSubtitleId = null
        restoreSubtitleOff = false
        hasSubRipDialogue = false
        mediaPlayer.setEventListener(null)
        mediaPlayer.stop()
        mediaPlayer.media = null
        closeOwnedMedia()
    }

    private fun loadPreparedMedia() {
        if (released || !surfaceReady) return
        val prepared =
            pendingMedia
                ?: run {
                    if (mediaLoaded && commands.playRequested) mediaPlayer.play()
                    return
                }
        val media = checkNotNull(prepared.media)
        mediaPlayer.media = media
        media.release()
        prepared.media = null
        pendingMedia = null
        activeMedia = prepared
        mediaLoaded = true
        chaptersRead = false
        applySubtitleLayout()
        listenForEvents()
        if (prepared.startPaused) startPreroll() else if (commands.playRequested) mediaPlayer.play()
    }

    private fun prepareMedia(
        uri: Uri,
        subtitleUri: Uri?,
        startPositionMs: Long,
        audioLanguage: String?,
        startPaused: Boolean,
    ): PreparedMedia {
        val result = PreparedMedia(uri, audioLanguage, startPaused)
        try {
            if (uri.scheme == "content") {
                result.descriptor =
                    context.contentResolver.openFileDescriptor(uri, "r")
                        ?: throw FileNotFoundException("Video provider returned no descriptor")
            }
            result.subtitleUri = subtitleUri?.let { subtitle ->
                if (subtitle.scheme != "content") subtitle.toString()
                else {
                    val ext =
                        subtitle.lastPathSegment
                            ?.substringAfterLast('.', "srt")
                            ?.lowercase()
                            ?.takeIf { it in setOf("srt", "ass", "ssa", "vtt", "sub") } ?: "srt"
                    val file = File.createTempFile("vlc_sub_", ".$ext", context.cacheDir)
                    result.subtitleFile = file
                    try {
                        val input =
                            context.contentResolver.openInputStream(subtitle)
                                ?: throw FileNotFoundException(
                                    "Subtitle provider returned no stream"
                                )
                        input.use { src -> file.outputStream().use { dst -> src.copyTo(dst) } }
                        Uri.fromFile(file).toString()
                    } catch (_: Exception) {
                        file.delete()
                        result.subtitleFile = null
                        null // Subtitle failure must not prevent watching the video.
                    }
                }
            }
            result.media =
                createMedia(result, startPositionMs).apply {
                    if (startPaused) addOption(":start-paused")
                }
            return result
        } catch (error: Exception) {
            result.close()
            throw error
        }
    }

    private fun createMedia(prepared: PreparedMedia, positionMs: Long): Media {
        val descriptor = prepared.descriptor
        val media =
            if (descriptor != null) Media(libVLC, descriptor.fileDescriptor)
            else Media(libVLC, prepared.uri)
        try {
            media.setHWDecoderEnabled(true, false)
            // Local SAF files do not need the default one-second decoder lead. Less queued
            // audio means less silence when VLC discards the old-rate samples at a rate change.
            media.addOption(":file-caching=300")
            if (positionMs > 0) {
                media.addOption(String.format(Locale.US, ":start-time=%.3f", positionMs / 1000.0))
            }
            prepared.audioLanguage?.let { media.addOption(":audio-language=$it") }
            prepared.subtitleUri?.let {
                media.addSlave(IMedia.Slave(IMedia.Slave.Type.Subtitle, 4, it))
            }
            return media
        } catch (error: Exception) {
            media.release()
            throw error
        }
    }

    private fun closeOwnedMedia() {
        pendingMedia?.close()
        activeMedia?.close()
        pendingMedia = null
        activeMedia = null
    }

    /** Snapshot used by instrumentation/profiling; never polled per-frame by the app. */
    internal fun videoStats(): IMedia.Stats? {
        if (released || !mediaLoaded) return null
        val media = mediaPlayer.media ?: return null
        return try {
            media.stats
        } finally {
            media.release()
        }
    }

    private class PreparedMedia(
        val uri: Uri,
        val audioLanguage: String?,
        val startPaused: Boolean,
    ) : AutoCloseable {
        var media: Media? = null
        var descriptor: ParcelFileDescriptor? = null
        var subtitleFile: File? = null
        var subtitleUri: String? = null

        override fun close() {
            media?.release()
            media = null
            try {
                descriptor?.close()
            } finally {
                descriptor = null
                subtitleFile?.delete()
                subtitleFile = null
            }
        }
    }
}
