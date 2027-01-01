package com.singam.lionlibrary.presentation.player

import android.content.Intent
import android.os.SystemClock
import android.view.ViewGroup
import androidx.core.net.toUri
import androidx.lifecycle.*
import com.singam.lionlibrary.R
import com.singam.lionlibrary.domain.model.*
import com.singam.lionlibrary.domain.repository.*
import com.singam.lionlibrary.domain.usecase.IntroMatchPlaybackGate
import com.singam.lionlibrary.domain.usecase.LaunchPlayerUseCase
import com.singam.lionlibrary.domain.usecase.SkipSegmentSession
import com.singam.lionlibrary.presentation.common.*
import com.singam.lionlibrary.presentation.player.engine.*
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class PlayerState(
    val title: String = "",
    val subtitle: String = "",
    val isPlaying: Boolean = false,
    val playbackState: EnginePlaybackState = EnginePlaybackState.IDLE,
    /** Bumped by every user seek/scrub, so position-dependent UI timers restart on a seek. */
    val seekRevision: Int = 0,
    val durationMs: Long = 0,
    val showControls: Boolean = true,
    val isExternalFallbackLoading: Boolean = false,
    val engineType: EngineType = EngineType.EXOPLAYER,
    val session: Long = 0,
    val failure: UiText? = null,
    val audioTracks: List<EngineTrackInfo> = emptyList(),
    val subtitleTracks: List<EngineTrackInfo> = emptyList(),
    val isEpisode: Boolean = false,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val isLocked: Boolean = false,
    val panel: PlayerPanel = PlayerPanel.NONE,
    val playbackSpeed: Float = 1f,
    val aspectMode: AspectMode = AspectMode.FIT,
    val audioDelayMs: Long = 0,
    val subtitleDelayMs: Long = 0,
    val subtitleScale: Float = 1f,
    /** Steps above (positive) or below (negative) the default subtitle height. */
    val subtitlePosition: Float = 0f,
    val supportsSubtitleDelay: Boolean = false,
    val supportsSubtitleScale: Boolean = false,
    val supportsSubtitlePosition: Boolean = false,
    /** null shows every language; "" groups tracks without a language tag. */
    val subtitleLanguageFilter: String? = null,
    val subtitleFiles: PlayerSubtitleFiles = PlayerSubtitleFiles(),
    val info: PlayerInfoUi? = null,
    val logoPath: String? = null,
    val overview: String? = null,
    /** Skip button for the segment the position is inside; shown even while controls are hidden. */
    val skipButton: SkipSegmentType? = null,
    /** The skip button's auto-skip countdown; null when it waits for a tap instead. */
    val skipCountdown: SkipCountdown? = null,
    /** Chapters of the current file, drawn on the seek bar; empty when it has none. */
    val chapters: List<PlaybackChapter> = emptyList(),
    /** The Show chapters setting: off hides marks and names. Skip buttons still use [chapters]. */
    val showChapters: Boolean = true,
    /** Press-and-hold on the video is playing at 2x; release restores [playbackSpeed]. */
    val isHoldSpeedActive: Boolean = false,
    /** The playing episode's id; 0 for a movie. */
    val episodeId: Long = 0,
    val season: Int? = null,
    /** Every local episode of the show, for the swipe-up episodes sheet. */
    val showEpisodes: PlayerShowEpisodes = PlayerShowEpisodes(),
    /** Season tab open in the episodes sheet. */
    val episodesSeason: Int? = null,
    val videoPath: String? = null,
) {
    /** The paused "You're watching" card: subtitles and the skip button step aside for it. */
    val isPauseCardVisible: Boolean
        get() =
            !showControls &&
                !isLocked &&
                !isPlaying &&
                playbackState == EnginePlaybackState.READY &&
                panel == PlayerPanel.NONE &&
                failure == null &&
                durationMs > 0
}

/**
 * Auto-skip progress for the segment starting at [segmentStartMs]: [elapsedMs] of [totalMs] had
 * passed when it last started or stopped counting. It counts only while [isRunning] (playing, with
 * nothing covering the button); the button animates the rest itself.
 */
data class SkipCountdown(
    val segmentStartMs: Long,
    val elapsedMs: Long,
    val isRunning: Boolean,
    val totalMs: Long = AUTO_SKIP_DELAY_MS,
)

/** How long a skip button counts down before it skips by itself. */
const val AUTO_SKIP_DELAY_MS = 4_000L
private const val AUTO_SKIP_TICK_MS = 100L

enum class PlayerPanel {
    NONE,
    SUBTITLES,
    SUBTITLE_FILES,
    AUDIO,
    SPEED,
    INFO,
    /** Swipe-up row of the show's episodes; shows only. */
    EPISODES,
}

data class PlayerSubtitleFiles(
    val configured: Boolean? = null,
    val results: List<OnlineSubtitle>? = null,
    val saved: List<LocalSubtitle> = emptyList(),
    val selectedUri: String? = null,
    val working: Boolean = false,
    val error: SubtitleError? = null,
    val writeFolder: SubtitleWriteFolder? = null,
)

private val subtitleLanguageCode = Regex("[A-Za-z]{2,3}(?:-[A-Za-z]{2})?")

internal fun isSubtitleLanguage(value: String): Boolean = subtitleLanguageCode.matches(value)

/** The show's local episodes with their watch state, kept across episode changes. */
data class PlayerShowEpisodes(
    val showId: Long = 0,
    val episodes: List<Episode> = emptyList(),
    /** Fraction watched per episode id, 0..1. */
    val progress: Map<Long, Float> = emptyMap(),
    val watchedIds: Set<Long> = emptySet(),
) {
    val seasons: List<Int>
        get() = episodes.map { it.seasonNumber }.distinct().sorted()
}

/** Snapshot for the info overlay, taken when it opens. */
data class PlayerInfoUi(
    val fileName: String,
    val engineType: EngineType,
    val video: EngineVideoInfo?,
    val audio: EngineTrackInfo?,
    val subtitle: EngineTrackInfo?,
    val videoHasHdr: Boolean? = null,
    val fileSizeBytes: Long? = null,
)

sealed interface PlayerAction {
    data object Play : PlayerAction

    data object OnPlayPause : PlayerAction

    data object Pause : PlayerAction

    data class OnSeek(val positionMs: Long) : PlayerAction

    data class OnDialogueDrag(val offsetPx: Float?) : PlayerAction

    data class OnDialogueSwipe(val positionMs: Long, val step: DialogueStep) : PlayerAction

    data class OnSeekBy(val offsetMs: Long) : PlayerAction

    data class OnScrub(val positionMs: Long) : PlayerAction

    data object OnScrubEnd : PlayerAction

    /** The timeline keeps its preview local. Suspend auto-skip until release or cancellation. */
    data class OnTimelineDrag(val active: Boolean) : PlayerAction

    data class OnControlsVisibilityChanged(val isVisible: Boolean) : PlayerAction

    data object OnPlayNext : PlayerAction

    data object OnPlayPrevious : PlayerAction

    data object OnExternalFallback : PlayerAction

    data class ExternalLaunchResult(val succeeded: Boolean) : PlayerAction

    data class SelectAudio(val id: String) : PlayerAction

    data class SelectSubtitle(val id: String?) : PlayerAction

    data class SearchSubtitles(val query: String, val language: String) : PlayerAction

    data class SetSubtitleApiKey(val key: String) : PlayerAction

    data class DownloadSubtitle(val result: OnlineSubtitle) : PlayerAction

    data class SelectSubtitleFile(val file: LocalSubtitle) : PlayerAction

    data class SubtitleFolderPicked(val treeUri: String?) : PlayerAction

    data object Retry : PlayerAction

    data class OnLockChange(val isLocked: Boolean) : PlayerAction

    data class OnPanelChange(val panel: PlayerPanel) : PlayerAction

    data class OnSpeedSelect(val speed: Float) : PlayerAction

    data object OnAspectCycle : PlayerAction

    data class OnHostVisibilityChanged(val isVisible: Boolean) : PlayerAction

    data class OnAudioDelayChange(val deltaMs: Long) : PlayerAction

    data object OnAudioDelayReset : PlayerAction

    data class OnSubtitleDelayChange(val deltaMs: Long) : PlayerAction

    data object OnSubtitleDelayReset : PlayerAction

    data class OnSubtitleScaleChange(val delta: Float) : PlayerAction

    /** +1 raises the subtitles one step, -1 lowers them. */
    data class OnSubtitlePositionChange(val delta: Float) : PlayerAction

    data class OnSubtitleLanguageFilter(val language: String?) : PlayerAction

    data object OnSkipSegment : PlayerAction

    data object OnPictureTapped : PlayerAction

    /** Finger held on the video (true) or released (false). Ignored while locked or failed. */
    data class OnHoldSpeedChange(val isHeld: Boolean) : PlayerAction

    data class OnEpisodesSeasonSelect(val season: Int) : PlayerAction

    /** An episode picked in the episodes sheet; the playing one just closes the sheet. */
    data class OnEpisodeSelect(val episodeId: Long) : PlayerAction
}

sealed interface PlayerEvent {
    data object NavigateBack : PlayerEvent

    data class LaunchExternalPlayer(val intent: Intent) : PlayerEvent

    data class ShowError(val message: UiText) : PlayerEvent
}

class PlayerViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: PlaybackRepository,
    private val launchPlayerUseCase: LaunchPlayerUseCase,
    private val settings: SettingsRepository,
    private val factory: PlayerEngineFactory,
    private val focus: PlaybackAudioFocus,
    private val trackPreferences: TrackPreferenceRepository,
    skipSegments: SkipSegmentRepository,
    private val subtitleRepository: OnlineSubtitleRepository? = null,
    private val introMatchPlaybackGate: IntroMatchPlaybackGate? = null,
    private val dialogueNavigator: DialogueNavigator? = null,
) : ViewModel() {
    private val mediaType =
        // Typed route arguments arrive as the enum; restored/legacy state may hold its name.
        when (val stored = checkNotNull(savedStateHandle.get<Any>("mediaType"))) {
            is MediaType -> stored
            else -> MediaType.valueOf(stored.toString())
        }
    private val mediaId = checkNotNull(savedStateHandle.get<Long>("mediaId"))
    private val mutableState = MutableStateFlow(PlayerState())
    val state = mutableState.asStateFlow()

    internal val maxBrightnessOnEntry = settings.maxPlayerBrightness
    internal val playerGestures = settings.playerGestures

    // Keep the twice-per-second position ticks out of the main UI state.
    private val mutablePosition = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = mutablePosition.asStateFlow()
    private val mutableEvents = Channel<PlayerEvent>(Channel.BUFFERED)
    val events = mutableEvents.receiveAsFlow()
    // Owned here only; the screen reaches it through [attachVideoSurface].
    private var engine: LionPlayerEngine? = null

    private var target: PlaybackTarget? = null
    private var observer: Job? = null
    private var ticker: Job? = null
    private var scrubbing = false
    private var pendingSeekMs: Long? = null
    private var seekIssuedAt = 0L
    private var confirmedPositionMs = 0L
    private val preferenceWrites = Mutex()
    private val trackDefaults = PlayerTrackDefaults()
    private var trackRevision = -1L
    private var recovered = false
    private var ended = false
    private var reachedCredits = false
    private var transitioning = false
    private var pausedByLifecycle = false
    private var playRequested = false
    private val transition = Mutex()
    private val skipSession = SkipSegmentSession(skipSegments, viewModelScope)
    private var countdownSegment: SkipSegment? = null
    private var countdown: Job? = null
    // Segments already skipped or explicitly dismissed keep only the manual button.
    private val manualOnly = mutableSetOf<SkipSegment>()
    private var engineSeekable = false
    private var episodesJob: Job? = null
    private var adjacentJob: Job? = null
    private var dialogueJob: Job? = null
    private var subtitleJob: Job? = null
    private var infoJob: Job? = null
    private var pendingSubtitle: OnlineSubtitle? = null

    init {
        introMatchPlaybackGate?.opened()
        viewModelScope.launch {
            settings.onlineSkipTimes.distinctUntilChanged().collect {
                skipSession.setOnlineEnabled(it)
            }
        }
        viewModelScope.launch {
            settings.showChapters.distinctUntilChanged().collect { show ->
                mutableState.update { it.copy(showChapters = show) }
            }
        }
        viewModelScope.launch { skipSession.segments.collect { refreshSkipButton() } }
        viewModelScope.launch {
            // Keyed by session so the next file's engine is hidden too when the card stays up.
            state
                .map { it.session to it.isPauseCardVisible }
                .distinctUntilChanged()
                .collect { (_, hidden) -> engine?.setSubtitlesHidden(hidden) }
        }
        runTransition { openCurrentTarget() }
    }

    private suspend fun openCurrentTarget() {
        val current = target
        val id = current?.episodeId?.takeIf { it != 0L } ?: current?.mediaId ?: mediaId
        val resolved = repository.target(current?.type ?: mediaType, id)
        if (resolved == null) {
            mutableState.update {
                it.copy(videoPath = null, failure = UiText.Resource(R.string.file_access_error))
            }
            return
        }
        // A manually selected sidecar belongs to this file and may only exist in this session.
        val sidecar = current?.takeIf { it.filePath == resolved.filePath }?.subtitlePath
        open(if (sidecar != null) resolved.copy(subtitlePath = sidecar) else resolved)
    }

    /** Binds the current engine's video output to the surface the screen created for it. */
    fun attachVideoSurface(view: ViewGroup) {
        engine?.attachToView(view)
    }

    fun setSubtitleLimit(windowY: Float?) {
        engine?.setSubtitleLimit(windowY)
    }

    fun testSubtitleTouch(windowX: Float, windowY: Float, onResult: (SubtitleHit?) -> Unit) {
        val active = engine
        if (active == null) return onResult(null)
        // A decoder can clear the cue during a step. A reverse swipe at this point
        // should move back one line, just as it would once that cue is drawn.
        val awaitingCue = active.subtitleSlide?.awaitingCue == true
        active.testSubtitleTouch(windowX, windowY) { hit ->
            onResult(if (awaitingCue && hit?.inGap == true) hit.copy(inGap = false) else hit)
        }
    }

    private suspend fun open(next: PlaybackTarget, vlcResumeMs: Long? = null) {
        transitioning = true
        try {
            dialogueJob?.cancel()
            subtitleJob?.cancel()
            infoJob?.cancel()
            pendingSubtitle = null
            // Previous progress has already been captured. Detach its observer before releasing it.
            observer?.cancelAndJoin()
            ticker?.cancelAndJoin()
            focus.abandon()
            playRequested = false
            engine?.release()
            engine = null
            target = next
            ended = false
            reachedCredits = false
            recovered = false
            trackRevision = -1L
            engineSeekable = false
            scrubbing = false
            pendingSeekMs = null
            confirmedPositionMs = 0L
            skipSession.start(next.skipLookupKey()) { repository.localIntro(next) }
            cancelCountdown()
            manualOnly.clear()
            adjacentJob?.cancel()
            // These reads are independent. Resolve all of them before the single setMedia call.
            val (preferred, progress) =
                coroutineScope {
                    val tracks = async {
                        preferenceWrites.withLock { trackPreferences.get(next.mediaId) }
                    }
                    val history = async {
                        if (vlcResumeMs == null) repository.progress(next) else null
                    }
                    val preferred =
                        when {
                            vlcResumeMs != null || settings.forceLibVlc.first() -> EngineType.LIBVLC
                            next.preferredEngine == EngineType.LIBVLC.name &&
                                !repository.supportsExoPlayback(next) -> EngineType.LIBVLC
                            else -> EngineType.EXOPLAYER
                        }
                    trackDefaults.reset(tracks.await())
                    preferred to history.await()
                }
            val show = trackDefaults.preference.takeIf { next.episodeId != 0L }
            val languageType = next.languageType()
            val subtitleStyle =
                if (languageType == MediaType.ANIME) SubtitleStyle.ANIME
                else SubtitleStyle.MOVIES_AND_TV
            val selected = factory.create(preferred, subtitleStyle)
            engine = selected
            val previous = state.value
            selected.setPlaybackSpeed(previous.playbackSpeed)
            val movie = next.episodeId == 0L
            val aspect =
                if (movie) previous.aspectMode
                else
                    AspectMode.entries.firstOrNull { it.name == show?.aspectMode } ?: AspectMode.FIT
            val scale =
                if (movie) previous.subtitleScale
                else (show?.subtitleScale ?: 1f).coerceIn(MIN_SUBTITLE_SCALE, MAX_SUBTITLE_SCALE)
            val audioDelay =
                (show?.audioDelayMs ?: 0L).coerceIn(-MAX_AUDIO_DELAY_MS, MAX_AUDIO_DELAY_MS)
            val subtitleDelay =
                (show?.subtitleDelayMs ?: 0L).coerceIn(
                    -MAX_SUBTITLE_DELAY_MS,
                    MAX_SUBTITLE_DELAY_MS,
                )
            selected.setAspectMode(aspect)
            selected.setSubtitleScale(scale)
            val subtitlePosition =
                if (movie) SubtitleLayout.constrainPosition(preferred, previous.subtitlePosition)
                else
                    show?.subtitlePosition?.coerceAtMost(SubtitleLayout.MAX_POSITION.toFloat())
                        ?: 0f
            selected.setSubtitlePosition(subtitlePosition)
            selected.setPreferredAudioLanguage(trackDefaults.preferredAudioLanguage(languageType))
            mutableState.value =
                PlayerState(
                    title = next.title,
                    videoPath = next.filePath,
                    subtitle =
                        next.season?.let { season ->
                            "S$season E${next.episode}" +
                                (next.episodeEnd?.let { "–E$it" } ?: "") +
                                next.episodeTitle?.let { " · $it" }.orEmpty()
                        } ?: next.year?.toString().orEmpty(),
                    engineType = preferred,
                    session = state.value.session + 1,
                    isEpisode = next.episodeId != 0L,
                    logoPath = next.logoPath,
                    overview = next.overview,
                    isLocked = previous.isLocked,
                    playbackSpeed = previous.playbackSpeed,
                    aspectMode = aspect,
                    subtitleScale = scale,
                    subtitleLanguageFilter = show?.subtitleLanguageFilter,
                    audioDelayMs = audioDelay,
                    subtitleDelayMs = subtitleDelay,
                    subtitlePosition = subtitlePosition,
                    subtitleFiles = PlayerSubtitleFiles(selectedUri = next.subtitlePath),
                    showChapters = previous.showChapters,
                    supportsSubtitleDelay = selected.supportsSubtitleDelay,
                    supportsSubtitleScale = selected.supportsSubtitleScale,
                    supportsSubtitlePosition = selected.supportsSubtitlePosition,
                    episodeId = next.episodeId,
                    season = next.season,
                    showEpisodes =
                        previous.showEpisodes.takeIf { it.showId == next.mediaId }
                            ?: PlayerShowEpisodes(),
                )
            mutablePosition.value = 0L
            val path = next.filePath
            if (path.isNullOrBlank()) {
                mutableState.update {
                    it.copy(failure = UiText.Resource(R.string.file_access_error))
                }
                return
            }
            // The engine opens the file at the resume point; no seek once playback has begun.
            val resumeMs =
                vlcResumeMs
                    ?: progress?.takeIf { !it.completed && it.lastPositionMs > 0 }?.lastPositionMs
                    ?: 0L
            confirmedPositionMs = resumeMs
            mutablePosition.value = resumeMs
            selected.setMedia(path.toUri(), next.subtitlePath?.toUri(), resumeMs)
            selected.setAudioDelay(audioDelay)
            if (selected.supportsSubtitleDelay) selected.setSubtitleDelay(subtitleDelay)
            observe(selected)
            ticker = viewModelScope.launch {
                var ticks = 0
                while (isActive) {
                    delay(500)
                    if (!scrubbing) {
                        mutablePosition.value = confirmedPosition(selected)
                        refreshSkipButton()
                    }
                    if (state.value.isPlaying && ++ticks % 16 == 0)
                        save()?.let { checkSave(it.await()) }
                }
            }
            if (!pausedByLifecycle) play()
            // The episode sheet and navigation buttons must not hold up media preparation.
            observeEpisodes(next)
            if (next.episodeId != 0L) {
                adjacentJob = viewModelScope.launch {
                    try {
                        val hasNext = repository.adjacent(next, true) != null
                        val hasPrevious = repository.adjacent(next, false) != null
                        ensureActive()
                        mutableState.update {
                            it.copy(hasNext = hasNext, hasPrevious = hasPrevious)
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // Navigation stays disabled if the library cannot supply neighbours.
                    }
                }
            }
        } finally {
            transitioning = false
        }
    }

    private fun observe(selected: LionPlayerEngine) {
        observer = viewModelScope.launch {
            selected.state.collect { value ->
                // Completion is captured before exposing ENDED to lifecycle/UI observers.
                val newlyEnded = value.playbackState == EnginePlaybackState.ENDED && !ended
                if (newlyEnded || value.error != null) playRequested = false
                val completion =
                    if (newlyEnded) {
                        ended = true
                        save(true)
                    } else null
                mutableState.update {
                    it.copy(
                        isPlaying = value.isPlaying,
                        playbackState = value.playbackState,
                        durationMs = value.durationMs.takeIf { it > 0 } ?: it.durationMs,
                        chapters = value.chapters,
                    )
                }
                engineSeekable = value.isSeekable
                // Starts the online lookup once a duration is known; playback never waits for it.
                skipSession.onPlayback(value.durationMs, value.chapters)
                refreshSkipButton()
                refreshReadyTracks(value)
                if (newlyEnded) advanceAfterCompletion(completion)
                value.error?.let { failure ->
                    if (failure == PlaybackFailure.TRACK && !recovered) {
                        recovered = true
                        val position = selected.currentPositionMs.coerceAtLeast(0)
                        val current = target
                        selected.resetToDefaultTrackSelection()
                        current?.filePath?.let {
                            selected.setMedia(
                                it.toUri(),
                                current.subtitlePath?.toUri(),
                                position,
                            )
                            play()
                        }
                        mutableEvents.send(
                            PlayerEvent.ShowError(UiText.Resource(R.string.audio_track_recovered))
                        )
                    } else if (!tryVlcFallback(selected, failure)) {
                        selected.pause()
                        focus.abandon()
                        mutableState.update {
                            it.copy(
                                failure =
                                    UiText.Resource(
                                        if (failure == PlaybackFailure.FILE_ACCESS)
                                            R.string.file_access_error
                                        else R.string.playback_failure
                                    ),
                                showControls = true,
                            )
                        }
                    }
                }
            }
        }
    }

    private fun tryVlcFallback(selected: LionPlayerEngine, failure: PlaybackFailure): Boolean {
        val current = target ?: return false
        if (
            transitioning ||
                selected.engineType != EngineType.EXOPLAYER ||
                (failure != PlaybackFailure.DECODER && failure != PlaybackFailure.TRACK)
        )
            return false

        val resumeMs = confirmedPosition(selected)
        transitioning = true
        runTransition { open(current, vlcResumeMs = resumeMs) }
        return true
    }

    private fun refreshReadyTracks(value: EngineState) {
        if (
            value.playbackState == EnginePlaybackState.READY && trackRevision != value.trackRevision
        ) {
            applyDefaults()
            refreshTracks()
            trackRevision = value.trackRevision
        }
    }

    /**
     * The single guarded path after a file completes, whether it reached ENDED or its terminal
     * credits were skipped: wait for the completion write, then open the next episode once.
     */
    private fun advanceAfterCompletion(completion: Deferred<OperationResult<Unit, DataError>>?) {
        if (transitioning) return
        transitioning = true
        val completedTarget = target
        runTransition {
            completion?.let { checkSave(it.await()) }
            val current = target
            if (current != null && current == completedTarget) {
                val next = repository.adjacent(current, true)
                if (next != null) open(next)
                else {
                    // A movie or a show's final episode: nothing follows, so close the player.
                    focus.abandon()
                    mutableEvents.send(PlayerEvent.NavigateBack)
                }
            }
        }
    }

    private fun refreshSkipButton() {
        val current = state.value
        val segment =
            PlayerProgressPolicy.skipSegment(
                skipSession.segments.value,
                mutablePosition.value,
                current.durationMs,
                engineSeekable,
                ended,
                transitioning,
            )
        if (segment?.type != current.skipButton)
            mutableState.update { it.copy(skipButton = segment?.type) }
        refreshCountdown(segment)
        if (
            current.isPlaying &&
                current.playbackState == EnginePlaybackState.READY &&
                !ended &&
                !transitioning &&
                !scrubbing &&
                pendingSeekMs == null &&
                skipSession.segments.value.any {
                    it.type == SkipSegmentType.CREDITS && confirmedPositionMs >= it.startMs
                }
        )
            markCreditsReached()
    }

    private fun markCreditsReached() {
        val current = target ?: return
        if (current.episodeId == 0L || reachedCredits) return
        reachedCredits = true
        save()?.let { result -> viewModelScope.launch { checkSave(result.await()) } }
    }

    /** Each offered segment can skip itself once after [AUTO_SKIP_DELAY_MS] of playback. */
    private fun refreshCountdown(segment: SkipSegment?) {
        val eligible = segment?.takeIf { candidate ->
            manualOnly.none { previous ->
                previous.type == candidate.type &&
                    previous.startMs < (candidate.endMs ?: Long.MAX_VALUE) &&
                    candidate.startMs < (previous.endMs ?: Long.MAX_VALUE)
            }
        }
        if (eligible == countdownSegment) return
        cancelCountdown()
        eligible ?: return
        countdownSegment = eligible
        countdown = viewModelScope.launch {
            var elapsed = 0L
            var running: Boolean? = null
            while (elapsed < AUTO_SKIP_DELAY_MS) {
                val counting = canCountDown()
                if (counting != running) {
                    running = counting
                    mutableState.update {
                        it.copy(skipCountdown = SkipCountdown(eligible.startMs, elapsed, counting))
                    }
                }
                delay(AUTO_SKIP_TICK_MS)
                if (counting && canCountDown()) elapsed += AUTO_SKIP_TICK_MS
            }
            // The offered segment can change while a seek or a provider update is in flight.
            if (countdownSegment == eligible && canCountDown()) skipSegment(eligible)
            if (countdownSegment == eligible) cancelCountdown()
        }
    }

    // Only while the viewer can see the button count: playing, unlocked, nothing on top of it.
    private fun canCountDown(): Boolean {
        val current = state.value
        return current.isPlaying &&
            current.playbackState == EnginePlaybackState.READY &&
            pendingSeekMs == null &&
            !scrubbing &&
            !current.isLocked &&
            current.panel == PlayerPanel.NONE &&
            current.failure == null
    }

    private fun cancelCountdown() {
        countdown?.cancel()
        countdown = null
        countdownSegment = null
        if (state.value.skipCountdown != null) mutableState.update { it.copy(skipCountdown = null) }
    }

    // Anchor the swipe at touch-down, before a short line can disappear under the finger.
    internal fun subtitleClock(): Long {
        pendingSeekMs?.let {
            return it
        }
        val active = engine ?: return mutablePosition.value
        // Playback can cross a boundary before the renderer has changed the displayed line.
        return active.visibleSubtitleStartMs?.plus(state.value.subtitleDelayMs)
            ?: active.currentPositionMs
    }

    private fun stepDialogue(action: PlayerAction.OnDialogueSwipe) {
        dialogueJob?.cancel()
        val settle = engine?.subtitleSlide?.release(action.step == DialogueStep.NEXT)
        dialogueJob = viewModelScope.launch {
            var destination: Long? = null
            try {
                destination = dialogueDestination(action)
            } finally {
                settle?.invoke(destination != null)
            }
            destination?.let(::userSeek)
        }
    }

    private suspend fun dialogueDestination(action: PlayerAction.OnDialogueSwipe): Long? {
        val navigator = dialogueNavigator ?: return null
        val current = target ?: return null
        val before = state.value
        if (!engineSeekable || transitioning || ended || before.isLocked || scrubbing) return null
        val tracks = before.subtitleTracks
        val selected = tracks.firstOrNull { it.isSelected } ?: return null
        val path =
            (if (selected.isExternal) current.subtitlePath else current.filePath) ?: return null
        val index =
            if (selected.isExternal) null else tracks.filterNot { it.isExternal }.indexOf(selected)
        val delayMs = before.subtitleDelayMs
        val uri = path.toUri()
        val timeMs = action.positionMs - delayMs
        val at =
            try {
                index?.let { engine?.indexedDialogue(uri, it, timeMs, action.step) }
                    ?: navigator.adjacent(uri, index, timeMs, action.step)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableEvents.send(
                    PlayerEvent.ShowError(UiText.Resource(R.string.dialogue_unavailable))
                )
                return null
            } ?: return null
        val now = state.value
        if (
            target !== current ||
                transitioning ||
                ended ||
                now.isLocked ||
                scrubbing ||
                now.seekRevision != before.seekRevision ||
                now.subtitleDelayMs != delayMs ||
                now.subtitleTracks != tracks ||
                now.failure != null ||
                now.panel != PlayerPanel.NONE
        )
            return null
        val destination = at + delayMs
        if (now.durationMs > 0 && destination >= now.durationMs) return null
        return destination
    }

    private fun seekBy(offsetMs: Long) {
        // The UI clock can be 500 ms stale (a full second at 2x). Accumulate rapid taps on
        // the pending target until the engine has actually caught up.
        val base =
            if (scrubbing || pendingSeekMs != null) mutablePosition.value
            else engine?.let(::confirmedPosition) ?: mutablePosition.value
        userSeek(base + offsetMs.coerceAtMost(Long.MAX_VALUE - base))
    }

    private fun userSeek(position: Long) {
        // Give the viewer a fresh countdown once playback resumes at the new position.
        cancelCountdown()
        seek(position)
    }

    private fun skipSegment(expected: SkipSegment? = null) {
        val current = state.value
        if (!engineSeekable || ended || transitioning) return
        val segment =
            SkipSegmentPolicy.active(
                skipSession.segments.value,
                mutablePosition.value,
                current.durationMs,
            ) ?: return
        if (expected != null && expected != segment) {
            cancelCountdown()
            return
        }
        manualOnly += segment
        cancelCountdown()
        val end = segment.endMs
        if (end == null || SkipSegmentPolicy.isTerminal(segment, current.durationMs)) {
            // Finishing the file is not a seek to its end: complete it exactly like ENDED. A paused
            // viewer stays paused because pause() already set pausedByLifecycle.
            engine?.pause()
            ended = true
            refreshSkipButton()
            advanceAfterCompletion(save(true))
        } else {
            if (segment.type == SkipSegmentType.CREDITS) markCreditsReached()
            seek(end)
        }
    }

    private fun play() {
        val selected = engine ?: return
        if (!playRequested) playRequested = focus.request { onAction(PlayerAction.Pause) }
        if (playRequested) selected.play()
    }

    private fun requestPlay() {
        if (transitioning || state.value.failure != null) return
        if (ended) {
            onAction(PlayerAction.Retry)
        } else {
            pausedByLifecycle = false
            play()
        }
    }

    private fun pause() {
        pausedByLifecycle = true
        playRequested = false
        engine?.pause()
        setHoldSpeed(false)
        focus.abandon()
        save()
    }

    private fun applyDefaults() {
        val selected = engine ?: return
        trackDefaults.apply(selected, target?.languageType() ?: mediaType) { external ->
            rememberShow {
                copy(
                    subtitle = SavedTrackMatcher.toSaved(external),
                    subtitlesOff = false,
                    subtitleLanguageFilter = null,
                )
            }
        }
    }

    /** Language rules for the file: anime (including anime films) prefers Japanese audio. */
    private fun PlaybackTarget.languageType(): MediaType =
        if (preferJapaneseAudio) MediaType.ANIME else type

    /** Keeps the show's episodes and their progress current for the episodes sheet. */
    private fun observeEpisodes(next: PlaybackTarget) {
        if (next.episodeId == 0L) {
            episodesJob?.cancel()
            episodesJob = null
            return
        }
        if (episodesJob?.isActive == true && state.value.showEpisodes.showId == next.mediaId) return
        episodesJob?.cancel()
        val showId = next.mediaId
        episodesJob = viewModelScope.launch {
            combine(repository.episodes(showId), repository.showProgress(showId)) {
                    episodes,
                    progress ->
                    PlayerShowEpisodes(
                        showId = showId,
                        episodes = episodes,
                        progress = progress.associate { it.episodeId to it.progress },
                        watchedIds = progress.filter { it.completed }.map { it.episodeId }.toSet(),
                    )
                }
                .catch { emit(PlayerShowEpisodes(showId = showId)) }
                .collect { episodes -> mutableState.update { it.copy(showEpisodes = episodes) } }
        }
    }

    private fun refreshTracks() {
        mutableState.update {
            it.copy(
                audioTracks = engine?.getAudioTracks().orEmpty(),
                subtitleTracks = engine?.getSubtitleTracks().orEmpty(),
            )
        }
    }

    fun onAction(action: PlayerAction) {
        when (action) {
            PlayerAction.Play -> requestPlay()
            PlayerAction.OnPlayPause -> {
                if (playRequested && !ended) pause() else requestPlay()
            }
            PlayerAction.Pause -> pause()
            is PlayerAction.OnHostVisibilityChanged -> engine?.setHostVisible(action.isVisible)
            is PlayerAction.OnSeek -> userSeek(action.positionMs)
            is PlayerAction.OnDialogueDrag -> {
                if (action.offsetPx != null) dialogueJob?.cancel()
                engine?.subtitleSlide?.drag(action.offsetPx)
            }
            is PlayerAction.OnDialogueSwipe -> stepDialogue(action)
            is PlayerAction.OnSeekBy -> seekBy(action.offsetMs)
            is PlayerAction.OnTimelineDrag -> scrubbing = action.active
            is PlayerAction.OnScrub -> {
                scrubbing = true
                mutablePosition.value = action.positionMs.coerceAtLeast(0)
                mutableState.update { it.copy(seekRevision = it.seekRevision + 1) }
            }
            PlayerAction.OnScrubEnd -> {
                scrubbing = false
                userSeek(mutablePosition.value)
            }
            is PlayerAction.OnControlsVisibilityChanged ->
                mutableState.update { it.copy(showControls = action.isVisible) }
            PlayerAction.OnPlayNext -> move(true)
            PlayerAction.OnPlayPrevious -> move(false)
            PlayerAction.OnExternalFallback -> external()
            is PlayerAction.ExternalLaunchResult ->
                viewModelScope.launch {
                    if (action.succeeded) mutableEvents.send(PlayerEvent.NavigateBack)
                    else
                        mutableEvents.send(
                            PlayerEvent.ShowError(UiText.Resource(R.string.external_launch_error))
                        )
                }
            is PlayerAction.SelectAudio -> {
                val chosen = state.value.audioTracks.firstOrNull { it.id == action.id }
                engine?.selectAudioTrack(action.id)
                refreshTracks()
                trackDefaults.audioChosen(chosen)?.let(::rememberTracks)
            }
            is PlayerAction.SelectSubtitle -> {
                dialogueJob?.cancel()
                val chosen = state.value.subtitleTracks.firstOrNull { it.id == action.id }
                engine?.selectSubtitleTrack(action.id)
                refreshTracks()
                if (chosen?.isExternal != true) updateSubtitleFiles { copy(selectedUri = null) }
                trackDefaults.subtitleChosen(action.id, chosen)?.let(::rememberTracks)
            }
            is PlayerAction.SearchSubtitles -> {
                val query = action.query.trim().take(240)
                val language = action.language.trim().uppercase(Locale.ROOT)
                if (query.isNotEmpty() && isSubtitleLanguage(language)) {
                    subtitleTask { source, current ->
                        updateSubtitleFiles { copy(results = null) }
                        val results = source.search(current, query, language)
                        updateSubtitleFiles { copy(results = results) }
                    }
                }
            }
            is PlayerAction.SetSubtitleApiKey ->
                subtitleTask { source, _ ->
                    source.setApiKey(action.key.trim().take(256))
                    updateSubtitleFiles {
                        copy(configured = action.key.isNotBlank(), results = null)
                    }
                }
            is PlayerAction.DownloadSubtitle -> {
                if (state.value.subtitleFiles.results?.contains(action.result) == true) {
                    subtitleTask { source, current ->
                        val folder = source.folderRequiringWriteAccess(current)
                        if (folder == null) downloadSubtitle(source, current, action.result)
                        else {
                            pendingSubtitle = action.result
                            updateSubtitleFiles { copy(writeFolder = folder) }
                        }
                    }
                }
            }
            is PlayerAction.SubtitleFolderPicked -> {
                val result = pendingSubtitle
                pendingSubtitle = null
                updateSubtitleFiles { copy(writeFolder = null) }
                if (action.treeUri != null && result != null) {
                    subtitleTask { source, current ->
                        source.grantWriteAccess(current, action.treeUri)
                        downloadSubtitle(source, current, result)
                    }
                }
            }
            is PlayerAction.SelectSubtitleFile -> {
                if (state.value.subtitleFiles.saved.contains(action.file))
                    subtitleTask { _, current -> loadSubtitle(current, action.file) }
            }
            is PlayerAction.OnLockChange ->
                mutableState.update {
                    it.copy(
                        isLocked = action.isLocked,
                        panel = PlayerPanel.NONE,
                        showControls = !action.isLocked,
                    )
                }
            is PlayerAction.OnPanelChange -> openPanel(action.panel)
            is PlayerAction.OnSpeedSelect -> {
                val speed = action.speed.coerceIn(MIN_SPEED, MAX_SPEED)
                if (!state.value.isHoldSpeedActive && speed != state.value.playbackSpeed)
                    engine?.setPlaybackSpeed(speed)
                mutableState.update { it.copy(playbackSpeed = speed) }
            }
            is PlayerAction.OnHoldSpeedChange -> setHoldSpeed(action.isHeld)
            PlayerAction.OnAspectCycle -> {
                val next =
                    AspectMode.entries[
                            (state.value.aspectMode.ordinal + 1) % AspectMode.entries.size]
                engine?.setAspectMode(next)
                mutableState.update { it.copy(aspectMode = next) }
                rememberShow { copy(aspectMode = next.name) }
            }
            is PlayerAction.OnAudioDelayChange ->
                setAudioDelay(state.value.audioDelayMs + action.deltaMs)
            PlayerAction.OnAudioDelayReset -> setAudioDelay(0)
            is PlayerAction.OnSubtitleDelayChange ->
                setSubtitleDelay(state.value.subtitleDelayMs + action.deltaMs)
            PlayerAction.OnSubtitleDelayReset -> setSubtitleDelay(0)
            is PlayerAction.OnSubtitleScaleChange -> {
                val scale = ((state.value.subtitleScale + action.delta) * 100).roundToInt() / 100f
                val bounded = scale.coerceIn(MIN_SUBTITLE_SCALE, MAX_SUBTITLE_SCALE)
                engine?.setSubtitleScale(bounded)
                mutableState.update { it.copy(subtitleScale = bounded) }
                rememberShow { copy(subtitleScale = bounded) }
            }
            is PlayerAction.OnSubtitlePositionChange -> {
                val current = state.value
                val minimum =
                    engine?.minimumSubtitlePosition()
                        ?: SubtitleLayout.minimumPosition(current.engineType)
                val position =
                    SubtitleLayout.constrainPosition(
                        current.engineType,
                        current.subtitlePosition.coerceAtLeast(minimum) + action.delta,
                        minimum,
                    )
                if (position != current.subtitlePosition) {
                    engine?.setSubtitlePosition(position)
                    mutableState.update { it.copy(subtitlePosition = position) }
                    rememberShow { copy(subtitlePosition = position) }
                }
            }
            is PlayerAction.OnEpisodesSeasonSelect ->
                mutableState.update { it.copy(episodesSeason = action.season) }
            is PlayerAction.OnEpisodeSelect -> selectEpisode(action.episodeId)
            is PlayerAction.OnSubtitleLanguageFilter -> {
                mutableState.update { it.copy(subtitleLanguageFilter = action.language) }
                rememberShow { copy(subtitleLanguageFilter = action.language) }
            }
            PlayerAction.OnSkipSegment -> skipSegment()
            PlayerAction.OnPictureTapped -> {
                if (state.value.skipCountdown?.isRunning == true) {
                    countdownSegment?.let { manualOnly += it }
                    cancelCountdown()
                }
            }
            PlayerAction.Retry -> {
                if (!transitioning) {
                    transitioning = true
                    val snapshot = save()
                    runTransition {
                        snapshot?.let { checkSave(it.await()) }
                        pausedByLifecycle = false
                        openCurrentTarget()
                    }
                }
            }
        }
    }

    /**
     * Temporary 2x while a finger is held on the video. The chosen speed stays in state and is
     * restored on release; nothing is saved. Not while locked, failed or not playing.
     */
    private fun setHoldSpeed(held: Boolean) {
        val current = state.value
        if (held) {
            if (current.isHoldSpeedActive || current.isLocked || current.failure != null) return
            if (!current.isPlaying) return
            if (current.playbackSpeed != HOLD_SPEED) engine?.setPlaybackSpeed(HOLD_SPEED)
            mutableState.update { it.copy(isHoldSpeedActive = true) }
        } else if (current.isHoldSpeedActive) {
            if (current.playbackSpeed != HOLD_SPEED) engine?.setPlaybackSpeed(current.playbackSpeed)
            mutableState.update { it.copy(isHoldSpeedActive = false) }
        }
    }

    /** Saves the viewer's track choice for the whole movie or show. */
    private fun rememberShow(change: TrackPreference.() -> TrackPreference) {
        if (target?.episodeId == 0L || engine == null) return
        rememberTracks(trackDefaults.update(change))
    }

    private fun rememberTracks(updated: TrackPreference) {
        val mediaId = target?.mediaId ?: return
        // Finish an explicit choice even if the player is closed immediately. A drag can
        // queue many intermediate positions, so only write the newest pending snapshot.
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            withContext(NonCancellable) {
                preferenceWrites.withLock {
                    if (trackDefaults.preference === updated)
                        trackPreferences.save(mediaId, updated)
                }
            }
        }
    }

    private fun openPanel(panel: PlayerPanel) {
        if (panel == PlayerPanel.EPISODES && !state.value.isEpisode) return
        infoJob?.cancel()
        if (panel == PlayerPanel.SUBTITLES || panel == PlayerPanel.AUDIO) refreshTracks()
        if (panel == PlayerPanel.SUBTITLE_FILES) {
            subtitleTask { source, current ->
                val configured = source.hasApiKey()
                updateSubtitleFiles { copy(configured = configured) }
                val saved = source.saved(current)
                updateSubtitleFiles { copy(saved = saved) }
            }
        }
        mutableState.update {
            it.copy(
                panel = panel,
                // The sheet opens on the playing episode's season.
                episodesSeason =
                    if (panel == PlayerPanel.EPISODES && it.panel != PlayerPanel.EPISODES) it.season
                    else it.episodesSeason,
                info = if (panel == PlayerPanel.INFO) infoSnapshot() else null,
                // Keep controls up underneath so closing a panel returns to them.
                showControls = it.showControls || panel != PlayerPanel.NONE,
            )
        }
        if (panel == PlayerPanel.INFO && state.value.info != null) {
            val current = target ?: return
            val session = state.value.session
            infoJob = viewModelScope.launch {
                launch {
                    val size = repository.fileSizeBytes(current)
                    updateInfo(session) { copy(fileSizeBytes = size) }
                }
                val hasHdr = repository.videoHasHdr(current)
                updateInfo(session) { copy(videoHasHdr = hasHdr) }
            }
        }
    }

    private fun updateInfo(session: Long, change: PlayerInfoUi.() -> PlayerInfoUi) {
        mutableState.update {
            if (it.session == session && it.panel == PlayerPanel.INFO)
                it.copy(info = it.info?.change())
            else it
        }
    }

    private fun updateSubtitleFiles(change: PlayerSubtitleFiles.() -> PlayerSubtitleFiles) {
        mutableState.update { it.copy(subtitleFiles = it.subtitleFiles.change()) }
    }

    private fun subtitleTask(work: suspend (OnlineSubtitleRepository, PlaybackTarget) -> Unit) {
        val source = subtitleRepository ?: return
        val current = target ?: return
        if (subtitleJob?.isActive == true || transitioning) return
        val session = state.value.session
        subtitleJob = viewModelScope.launch {
            updateSubtitleFiles { copy(working = true, error = null) }
            try {
                work(source, current)
            } catch (error: SubtitleException) {
                updateSubtitleFiles { copy(error = error.error) }
            } finally {
                if (state.value.session == session) updateSubtitleFiles { copy(working = false) }
            }
        }
    }

    private suspend fun loadSubtitle(current: PlaybackTarget, file: LocalSubtitle) {
        val path = current.filePath ?: return
        val selected = engine ?: return
        if (target !== current || transitioning || ended) return
        transition.withLock {
            transitioning = true
            try {
                val position = confirmedPosition(selected)
                val previous = state.value
                val resume = playRequested && !pausedByLifecycle
                selected.pause()
                pendingSeekMs = null
                confirmedPositionMs = position
                trackRevision = -1L
                trackDefaults.reloadWithExternal()
                target = current.copy(subtitlePath = file.uri)
                updateSubtitleFiles { copy(selectedUri = file.uri) }
                mutableState.update {
                    it.copy(
                        failure = null,
                        subtitleLanguageFilter = null,
                        subtitleTracks = emptyList(),
                    )
                }
                selected.replaceSidecar(path.toUri(), file.uri.toUri(), position, paused = !resume)
                refreshReadyTracks(selected.state.value)
                selected.setPlaybackSpeed(previous.playbackSpeed)
                selected.setAudioDelay(previous.audioDelayMs)
                if (selected.supportsSubtitleDelay)
                    selected.setSubtitleDelay(previous.subtitleDelayMs)
                if (resume && playRequested && !pausedByLifecycle) play()
            } finally {
                transitioning = false
            }
        }
    }

    private suspend fun downloadSubtitle(
        source: OnlineSubtitleRepository,
        current: PlaybackTarget,
        result: OnlineSubtitle,
    ) {
        val file = source.download(current, result)
        updateSubtitleFiles {
            copy(saved = (saved + file).distinctBy { it.uri }.sortedBy { it.name })
        }
        loadSubtitle(current, file)
    }

    private fun infoSnapshot(): PlayerInfoUi? {
        val current = target ?: return null
        val selected = engine ?: return null
        return PlayerInfoUi(
            fileName =
                current.filePath
                    ?.let { it.toUri().lastPathSegment }
                    ?.substringAfterLast('/')
                    ?.ifBlank { null } ?: current.title,
            engineType = selected.engineType,
            video = selected.getVideoInfo(),
            audio = selected.getAudioTracks().firstOrNull { it.isSelected },
            subtitle = selected.getSubtitleTracks().firstOrNull { it.isSelected },
        )
    }

    private fun setAudioDelay(delayMs: Long) {
        val bounded = delayMs.coerceIn(-MAX_AUDIO_DELAY_MS, MAX_AUDIO_DELAY_MS)
        engine?.setAudioDelay(bounded)
        mutableState.update { it.copy(audioDelayMs = bounded) }
        rememberShow { copy(audioDelayMs = bounded) }
    }

    private fun setSubtitleDelay(delayMs: Long) {
        val bounded = delayMs.coerceIn(-MAX_SUBTITLE_DELAY_MS, MAX_SUBTITLE_DELAY_MS)
        engine?.setSubtitleDelay(bounded)
        mutableState.update { it.copy(subtitleDelayMs = bounded) }
        rememberShow { copy(subtitleDelayMs = bounded) }
    }

    private fun confirmedPosition(selected: LionPlayerEngine): Long {
        val observed = selected.currentPositionMs.coerceAtLeast(0)
        val requested = pendingSeekMs
        if (requested != null) {
            val elapsed = SystemClock.elapsedRealtime() - seekIssuedAt
            val advance = 500 + (elapsed * state.value.playbackSpeed).toLong()
            if (observed >= requested - 400 && observed <= requested + advance) {
                pendingSeekMs = null
                // Decoders can land on the preceding frame. Keep the UI at the committed
                // seek boundary so a skip does not immediately reappear while paused.
                confirmedPositionMs = maxOf(requested, observed)
            } else if (
                elapsed >= 2_000 && selected.state.value.playbackState == EnginePlaybackState.READY
            ) {
                pendingSeekMs = null
                confirmedPositionMs = observed
            }
        } else {
            confirmedPositionMs = maxOf(confirmedPositionMs, observed)
        }
        return if (pendingSeekMs != null) requested ?: confirmedPositionMs else confirmedPositionMs
    }

    private fun seek(position: Long) {
        val duration = state.value.durationMs
        val bounded =
            if (duration > 0) position.coerceIn(0, duration) else position.coerceAtLeast(0)
        pendingSeekMs = bounded
        seekIssuedAt = SystemClock.elapsedRealtime()
        engine?.seekTo(bounded)
        mutablePosition.value = bounded
        mutableState.update { it.copy(seekRevision = it.seekRevision + 1) }
        refreshSkipButton()
    }

    private fun move(next: Boolean) {
        if (transitioning) return
        transitioning = true
        // Capture immediately, before querying or switching identity.
        val snapshot = save()
        runTransition {
            snapshot?.let { checkSave(it.await()) }
            val current = target
            if (current != null)
                repository.adjacent(current, next)?.let {
                    pausedByLifecycle = false
                    open(it)
                }
        }
    }

    /** Plays an episode picked in the sheet, saving the current one first like next/previous. */
    private fun selectEpisode(episodeId: Long) {
        mutableState.update { it.copy(panel = PlayerPanel.NONE) }
        val current = target ?: return
        if (episodeId == current.episodeId || transitioning) return
        transitioning = true
        val snapshot = save()
        runTransition {
            snapshot?.let { checkSave(it.await()) }
            val showType = target?.type ?: return@runTransition
            repository.target(showType, episodeId)?.let {
                pausedByLifecycle = false
                open(it)
            }
        }
    }

    private fun runTransition(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                transition.withLock { block() }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                engine?.pause()
                focus.abandon()
                mutableState.update {
                    it.copy(
                        isPlaying = false,
                        failure = UiText.Resource(R.string.playback_failure),
                        showControls = true,
                    )
                }
            } finally {
                transitioning = false
            }
        }
    }

    private fun external() {
        if (state.value.isExternalFallbackLoading) return
        val path = state.value.videoPath?.takeIf { it.isNotBlank() } ?: return
        pause()
        mutableState.update { it.copy(isExternalFallbackLoading = true) }
        viewModelScope.launch {
            try {
                mutableEvents.send(
                    PlayerEvent.LaunchExternalPlayer(
                        launchPlayerUseCase(path.toUri(), mutablePosition.value)
                    )
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableEvents.send(
                    PlayerEvent.ShowError(UiText.Resource(R.string.external_launch_error))
                )
            } finally {
                mutableState.update { it.copy(isExternalFallbackLoading = false) }
            }
        }
    }

    private fun save(completed: Boolean = ended): Deferred<OperationResult<Unit, DataError>>? {
        val selected = engine
        selected?.let(::confirmedPosition)
        val snapshot =
            PlayerProgressPolicy.snapshot(
                target,
                confirmedPositionMs,
                mutablePosition.value,
                engine?.durationMs,
                state.value.durationMs,
                completed,
                System.currentTimeMillis(),
                reachedCredits = reachedCredits,
            ) ?: return null
        return repository.save(snapshot)
    }

    private suspend fun checkSave(result: OperationResult<Unit, DataError>) {
        if (result is OperationResult.Failure)
            mutableEvents.send(PlayerEvent.ShowError(result.error.toUiText()))
    }

    companion object {
        const val MIN_SPEED = 0.25f
        const val MAX_SPEED = 3f
        const val MIN_SUBTITLE_SCALE = 0.5f
        const val MAX_SUBTITLE_SCALE = 2f
        const val MAX_AUDIO_DELAY_MS = 5_000L
        const val MAX_SUBTITLE_DELAY_MS = 60_000L
        const val HOLD_SPEED = 2f
    }

    override fun onCleared() {
        save()
        episodesJob?.cancel()
        observer?.cancel()
        ticker?.cancel()
        focus.abandon()
        engine?.release()
        engine = null
        introMatchPlaybackGate?.closed()
    }
}
