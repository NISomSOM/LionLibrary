package com.singam.lionlibrary.presentation.player

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.singam.lionlibrary.MainActivity
import com.singam.lionlibrary.R
import com.singam.lionlibrary.domain.model.EngineType
import com.singam.lionlibrary.domain.model.PlayerGesturePreferences
import com.singam.lionlibrary.presentation.common.UiText
import com.singam.lionlibrary.presentation.player.engine.AspectMode
import com.singam.lionlibrary.presentation.player.engine.DialogueStep
import com.singam.lionlibrary.presentation.player.engine.EnginePlaybackState
import com.singam.lionlibrary.presentation.player.engine.SubtitleHit
import com.singam.lionlibrary.presentation.player.engine.SubtitleLayout
import com.singam.lionlibrary.ui.theme.LionLayout
import com.singam.lionlibrary.ui.theme.LionLibraryTheme
import com.singam.lionlibrary.ui.theme.LionTheme
import java.util.TimeZone
import kotlin.math.roundToInt
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.videolan.libvlc.util.VLCVideoLayout

private const val PAUSE_CARD_DELAY_MS = 5_000L

fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

@Composable
fun PlayerRoot(onBack: () -> Unit, viewModel: PlayerViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val gestures by viewModel.playerGestures.collectAsStateWithLifecycle(PlayerGesturePreferences())
    // Read only inside the lambda below, so ticks recompose just the seek bar and time labels.
    val position by viewModel.positionMs.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clockTime by
        remember(context) { context.playerClockTimes() }
            .collectAsStateWithLifecycle(initialValue = "")
    val activity = context.findActivity()
    val host = activity as? MainActivity
    val pictureInPicture = host?.playerPictureInPicture
    val compact = pictureInPicture?.compact == true
    val canMinimize =
        state.failure == null &&
            (state.playbackState == EnginePlaybackState.READY || state.isPlaying)
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val miniUnavailableMessage = stringResource(R.string.player_mini_unavailable)
    val scope = rememberCoroutineScope()
    SideEffect {
        pictureInPicture?.updateAutoEnter(
            canMinimize &&
                state.isPlaying &&
                state.panel == PlayerPanel.NONE &&
                !state.isExternalFallbackLoading
        )
    }
    DisposableEffect(pictureInPicture) {
        onDispose { pictureInPicture?.updateAutoEnter(false) }
    }
    LaunchedEffect(compact, viewModel) {
        if (compact) {
            viewModel.onAction(PlayerAction.OnHoldSpeedChange(false))
            viewModel.onAction(PlayerAction.OnControlsVisibilityChanged(true))
        }
    }
    val view = LocalView.current

    DisposableEffect(view, state.isPlaying) {
        val previous = view.keepScreenOn
        view.keepScreenOn = state.isPlaying
        onDispose { view.keepScreenOn = previous }
    }

    // Hide system bars.
    DisposableEffect(activity) {
        val window = activity?.window
        var controller: WindowInsetsControllerCompat? = null
        if (window != null) {
            controller = WindowInsetsControllerCompat(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }

        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }

    // The brightness gesture overrides the window; give the rest of the app its own back.
    DisposableEffect(activity) {
        val window = activity?.window
        val original = window?.attributes?.screenBrightness
        onDispose {
            if (window != null && original != null) {
                window.attributes = window.attributes.apply { screenBrightness = original }
            }
        }
    }

    LaunchedEffect(activity, viewModel) {
        if (viewModel.maxBrightnessOnEntry.first()) {
            activity?.window?.let { window ->
                window.attributes = window.attributes.apply { screenBrightness = 1f }
            }
        }
    }

    // A pinned window is still visible after the activity loses focus.
    DisposableEffect(lifecycleOwner, viewModel, pictureInPicture) {
        val noisy =
            object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    viewModel.onAction(PlayerAction.Pause)
                }
            }
        ContextCompat.registerReceiver(
            context,
            noisy,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        val mediaSession = PlayerMediaSession(context, viewModel::onAction)
        val mediaState = scope.launch {
            viewModel.state.collect { mediaSession.update(it, viewModel.positionMs.value) }
        }
        var pausedOnFocusLoss = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    pausedOnFocusLoss = false
                    mediaSession.setForeground(true)
                }
                Lifecycle.Event.ON_PAUSE -> {
                    if (pictureInPicture?.keepPlayingOnPause != true) {
                        pausedOnFocusLoss = true
                        mediaSession.setForeground(false)
                        viewModel.onAction(PlayerAction.Pause)
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    if (!pausedOnFocusLoss) viewModel.onAction(PlayerAction.Pause)
                    mediaSession.setForeground(false)
                    viewModel.onAction(PlayerAction.OnHostVisibilityChanged(false))
                }
                Lifecycle.Event.ON_START ->
                    viewModel.onAction(PlayerAction.OnHostVisibilityChanged(true))
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mediaState.cancel()
            mediaSession.release()
            context.unregisterReceiver(noisy)
        }
    }

    // One-time events.
    LaunchedEffect(viewModel.events) {
        viewModel.events.collect { event ->
            when (event) {
                is PlayerEvent.NavigateBack -> {
                    if (pictureInPicture?.compact == true) activity.finish() else onBack()
                }
                is PlayerEvent.LaunchExternalPlayer -> {
                    try {
                        pictureInPicture?.updateAutoEnter(false)
                        context.startActivity(event.intent)
                        viewModel.onAction(PlayerAction.ExternalLaunchResult(true))
                    } catch (_: ActivityNotFoundException) {
                        viewModel.onAction(PlayerAction.ExternalLaunchResult(false))
                    } catch (_: SecurityException) {
                        viewModel.onAction(PlayerAction.ExternalLaunchResult(false))
                    }
                }
                is PlayerEvent.ShowError -> {
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            message = event.message.resolve(context),
                            duration = SnackbarDuration.Long,
                        )
                    }
                }
            }
        }
    }

    // Platform brightness/volume work lives here, not in the Screen.
    val levels =
        remember(activity) {
            AndroidPlayerLevelController(
                activity,
                context.getSystemService(Context.AUDIO_SERVICE) as AudioManager,
            )
        }
    val buttonVolumeLevels = remember {
        MutableSharedFlow<Float>(
            extraBufferCapacity = 1,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
    }
    DisposableEffect(host, lifecycleOwner, viewModel, levels) {
        val adjust: (Int) -> Boolean = { step ->
            if (
                lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
                    viewModel.state.value.isPlaying
            ) {
                buttonVolumeLevels.tryEmit(levels.stepVolume(step))
                true
            } else false
        }
        host?.adjustPlayerVolume = adjust
        onDispose { if (host?.adjustPlayerVolume === adjust) host.adjustPlayerVolume = null }
    }
    PlayerScreen(
        state = state,
        positionMs = { position },
        videoSurface = {
            key(state.session) {
                PlayerVideoSurface(state.engineType, onAttach = viewModel::attachVideoSurface)
            }
        },
        onAction = viewModel::onAction,
        onBack = onBack,
        snackbarHostState = snackbarHostState,
        levels = levels,
        subtitleHitTest = viewModel::testSubtitleTouch,
        subtitleClock = viewModel::subtitleClock,
        onSubtitleLimit = viewModel::setSubtitleLimit,
        buttonVolumeLevels = buttonVolumeLevels,
        gestures = gestures,
        clockTime = clockTime,
        compact = compact,
        onMinimize =
            pictureInPicture
                ?.takeIf { it.supported && canMinimize }
                ?.let { miniPlayer ->
                    {
                        if (!miniPlayer.enter()) {
                            scope.launch {
                                snackbarHostState.showSnackbar(miniUnavailableMessage)
                            }
                        }
                    }
                },
    )
}

private fun Context.playerClockTimes(): Flow<String> = callbackFlow {
    fun updateClock() {
        trySend(PlayerFormatting.wallClock(System.currentTimeMillis(), TimeZone.getDefault()))
    }

    val receiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = updateClock()
        }
    val filter =
        IntentFilter(Intent.ACTION_TIME_TICK).apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
    ContextCompat.registerReceiver(
        this@playerClockTimes,
        receiver,
        filter,
        ContextCompat.RECEIVER_NOT_EXPORTED,
    )
    updateClock()
    awaitClose { unregisterReceiver(receiver) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    state: PlayerState,
    positionMs: () -> Long,
    videoSurface: @Composable () -> Unit,
    onAction: (PlayerAction) -> Unit,
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    levels: PlayerLevelController = remember { InMemoryPlayerLevelController() },
    subtitleClock: () -> Long = positionMs,
    onSubtitleLimit: (Float?) -> Unit = {},
    subtitleHitTest: (Float, Float, (SubtitleHit?) -> Unit) -> Unit = { _, _, onResult ->
        onResult(null)
    },
    buttonVolumeLevels: Flow<Float> = emptyFlow(),
    gestures: PlayerGesturePreferences = PlayerGesturePreferences(),
    clockTime: String = "",
    compact: Boolean = false,
    onMinimize: (() -> Unit)? = null,
) {
    val context = LocalContext.current

    val showControls = state.showControls
    val currentState by rememberUpdatedState(state)
    val currentOnAction by rememberUpdatedState(onAction)
    val currentPosition by rememberUpdatedState(positionMs)
    val currentGestures by rememberUpdatedState(gestures)
    val currentSubtitleClock by rememberUpdatedState(subtitleClock)
    val currentSubtitleHitTest by rememberUpdatedState(subtitleHitTest)
    var gestureCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    // Compose-internal gesture feedback; the values they show come from the engine/controller.
    var brightnessLevel by remember { mutableStateOf<Float?>(null) }
    var brightnessDragging by remember { mutableStateOf(false) }
    var volumeLevel by remember { mutableStateOf<Float?>(null) }
    var volumeDragging by remember { mutableStateOf(false) }
    var dragVolume by remember { mutableFloatStateOf(0f) }
    var volumeButtonCount by remember { mutableIntStateOf(0) }
    var seekDrag by remember { mutableStateOf<SeekDragFeedback?>(null) }
    var doubleTap by remember { mutableStateOf<DoubleTapFeedback?>(null) }
    var doubleTapCount by remember { mutableIntStateOf(0) }

    // Keep each level pill up briefly after the finger lifts.
    LaunchedEffect(brightnessDragging) {
        if (!brightnessDragging) {
            delay(700)
            brightnessLevel = null
        }
    }
    LaunchedEffect(buttonVolumeLevels) {
        buttonVolumeLevels.collect { level ->
            dragVolume = level
            volumeLevel = level
            volumeButtonCount++
        }
    }
    LaunchedEffect(volumeDragging, volumeButtonCount) {
        if (!volumeDragging) {
            delay(700)
            volumeLevel = null
        }
    }
    // Each double tap restarts its short feedback label.
    LaunchedEffect(doubleTapCount) {
        if (doubleTapCount > 0) {
            delay(600)
            doubleTap = null
        }
    }

    val haptics = LocalHapticFeedback.current
    val gestureHandler =
        remember(levels, haptics, state.session) {
            object : PlayerGestureHandler {
                private var seekStartMs = 0L
                private var dialogueStartMs = 0L
                private var dragBrightness = 0f

                override fun onPictureTapped() = currentOnAction(PlayerAction.OnPictureTapped)

                override fun onTap() =
                    currentOnAction(
                        PlayerAction.OnControlsVisibilityChanged(!currentState.showControls)
                    )

                override fun onDoubleTap(zone: GestureZone) {
                    val feedback =
                        when (zone) {
                            GestureZone.LEFT ->
                                DoubleTapFeedback.Seek(
                                    -currentGestures.doubleTapBackwardDuration.ticks
                                )
                            GestureZone.RIGHT ->
                                DoubleTapFeedback.Seek(
                                    currentGestures.doubleTapForwardDuration.ticks
                                )
                            GestureZone.CENTER ->
                                if (currentState.isPlaying) DoubleTapFeedback.Paused
                                else DoubleTapFeedback.Resumed
                        }
                    currentOnAction(
                        if (feedback is DoubleTapFeedback.Seek)
                            PlayerAction.OnSeekBy(feedback.offsetTicks * 10L)
                        else PlayerAction.OnPlayPause
                    )
                    haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    doubleTap = feedback
                    doubleTapCount++
                }

                override fun onHoldStart() {
                    // Only a playing, unlocked player speeds up; feedback follows that state.
                    if (currentState.isPlaying && !currentState.isLocked)
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    currentOnAction(PlayerAction.OnHoldSpeedChange(true))
                }

                override fun onHoldEnd() = currentOnAction(PlayerAction.OnHoldSpeedChange(false))

                override fun onSeekDragStart() {
                    seekStartMs = currentPosition()
                    currentOnAction(PlayerAction.OnControlsVisibilityChanged(true))
                }

                override fun onSeekDrag(totalDxPx: Float, widthPx: Float) {
                    val duration = currentState.durationMs
                    val offset = PlayerGestureMath.seekOffsetMs(totalDxPx, widthPx, duration)
                    val target = PlayerGestureMath.seekTarget(seekStartMs, offset, duration)
                    currentOnAction(PlayerAction.OnScrub(target))
                    seekDrag = SeekDragFeedback(target - seekStartMs, target)
                }

                override fun onSeekDragEnd() {
                    currentOnAction(PlayerAction.OnScrubEnd)
                    seekDrag = null
                }

                override fun testSubtitleTouch(position: Offset, onResult: (SubtitleHit?) -> Unit) {
                    val coordinates = gestureCoordinates
                    if (
                        coordinates == null ||
                            !coordinates.isAttached ||
                            !currentState.supportsSubtitlePosition ||
                            currentState.panel != PlayerPanel.NONE ||
                            currentState.failure != null ||
                            currentState.isPauseCardVisible
                    ) {
                        onResult(null)
                    } else {
                        val point = coordinates.localToWindow(position)
                        dialogueStartMs = currentSubtitleClock()
                        currentSubtitleHitTest(point.x, point.y, onResult)
                    }
                }

                override fun onDialogueDrag(offsetPx: Float?) =
                    currentOnAction(PlayerAction.OnDialogueDrag(offsetPx))

                override fun onDialogueSwipe(step: DialogueStep) {
                    currentOnAction(PlayerAction.OnDialogueSwipe(dialogueStartMs, step))
                }

                override fun onSubtitleDrag(deltaY: Float, subtitleHeightPx: Int) {
                    currentOnAction(
                        PlayerAction.OnSubtitlePositionChange(
                            SubtitleLayout.dragSteps(deltaY, subtitleHeightPx)
                        )
                    )
                }

                override fun onLevelDrag(zone: GestureZone, deltaLevel: Float) {
                    // Brightness on the left, volume on the right; each pill shows on the opposite
                    // edge.
                    if (zone == GestureZone.LEFT) {
                        if (!brightnessDragging) dragBrightness = levels.brightness()
                        brightnessDragging = true
                        dragBrightness = (dragBrightness + deltaLevel).coerceIn(0f, 1f)
                        levels.setBrightness(dragBrightness)
                        brightnessLevel = dragBrightness
                    } else {
                        if (!volumeDragging) dragVolume = levels.volume()
                        volumeDragging = true
                        // Fractional target so slow drags still accumulate between volume steps.
                        dragVolume = (dragVolume + deltaLevel).coerceIn(0f, 1f)
                        levels.setVolume(dragVolume)
                        volumeLevel = dragVolume
                    }
                }

                override fun onLevelDragEnd(zone: GestureZone) {
                    if (zone == GestureZone.LEFT) brightnessDragging = false
                    else volumeDragging = false
                }

                override fun onSwipeUp() {
                    if (currentState.isEpisode)
                        currentOnAction(PlayerAction.OnPanelChange(PlayerPanel.EPISODES))
                }
            }
        }
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val systemGestures = WindowInsets.systemGestures
    val exclusion = {
        // At least 24 dp at each edge: back gestures and transient system bars live there.
        val minimum = with(density) { 24.dp.toPx() }
        GestureExclusion(
            leftPx = maxOf(systemGestures.getLeft(density, layoutDirection).toFloat(), minimum),
            rightPx = maxOf(systemGestures.getRight(density, layoutDirection).toFloat(), minimum),
            topPx = maxOf(systemGestures.getTop(density).toFloat(), minimum),
            bottomPx = maxOf(systemGestures.getBottom(density).toFloat(), minimum),
        )
    }

    var strip by
        remember(state.session, compact, state.failure, state.isLocked, state.durationMs > 0) {
            mutableStateOf<FilmstripSession?>(null)
        }
    var barTarget by remember(state.session) { mutableStateOf<Long?>(null) }
    val draggingTimeline by remember(state.session) { derivedStateOf { barTarget != null } }
    val seeking = strip != null || draggingTimeline
    if (draggingTimeline) {
        DisposableEffect(state.session) {
            onAction(PlayerAction.OnTimelineDrag(true))
            onDispose { onAction(PlayerAction.OnTimelineDrag(false)) }
        }
    }
    val frames = rememberSeekFrames(state.videoPath, state.session, seeking)

    // Auto-hide controls; an open panel keeps them up. Locked, the unlock button always fades.
    LaunchedEffect(compact, showControls, state.isPlaying, state.panel, state.isLocked, seeking) {
        if (
            !compact &&
                !seeking &&
                showControls &&
                state.panel == PlayerPanel.NONE &&
                (state.isPlaying || state.isLocked)
        ) {
            delay(3500)
            onAction(PlayerAction.OnControlsVisibilityChanged(false))
        }
    }

    // After 5 s paused and untouched, the controls step aside for the "You're watching" card.
    // Seeking or scrubbing changes the position and restarts the wait.
    LaunchedEffect(
        compact,
        showControls,
        state.isPlaying,
        state.playbackState,
        state.panel,
        state.isLocked,
        state.seekRevision,
        seeking,
    ) {
        if (
            !compact &&
                !seeking &&
                showControls &&
                !state.isPlaying &&
                !state.isLocked &&
                state.playbackState == EnginePlaybackState.READY &&
                state.panel == PlayerPanel.NONE &&
                state.failure == null &&
                state.durationMs > 0
        ) {
            delay(PAUSE_CARD_DELAY_MS)
            onAction(PlayerAction.OnControlsVisibilityChanged(false))
        }
    }

    // Back closes an open panel or sheet before it leaves the player.
    BackHandler(enabled = !compact && state.panel != PlayerPanel.NONE) {
        val previous =
            if (state.panel == PlayerPanel.SUBTITLE_FILES) PlayerPanel.SUBTITLES
            else PlayerPanel.NONE
        onAction(PlayerAction.OnPanelChange(previous))
    }

    Box(modifier = Modifier.fillMaxSize().background(LionTheme.colors.playerBackground)) {
        videoSurface()
        if (compact) return@Box
        strip?.let {
            PlayerFilmstrip(
                it,
                state.durationMs,
                frames,
                onAction,
                { strip = null },
                onSubtitleLimit,
            )
            return@Box
        }

        Box(
            Modifier.fillMaxSize()
                .testTag("player-gestures")
                .onGloballyPositioned { gestureCoordinates = it }
                .playerGestures(state.isLocked, gestures, exclusion, gestureHandler)
        )

        // Seek and speed feedback: shadowed text near the top, clear of the picture's centre.
        PlayerGestureFeedback(
            seekDrag = seekDrag,
            doubleTap = doubleTap,
            isHoldSpeedActive = state.isHoldSpeedActive,
            modifier =
                Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(top = 56.dp),
        )

        val unlocked = !state.isLocked
        val showPlaybackControls =
            showControls &&
                unlocked &&
                state.panel != PlayerPanel.INFO &&
                state.panel != PlayerPanel.SUBTITLES &&
                state.panel != PlayerPanel.SUBTITLE_FILES &&
                state.panel != PlayerPanel.AUDIO &&
                state.panel != PlayerPanel.EPISODES
        // Measure the whole footer, including title, optional chapter and safe insets.
        // AnimatedVisibility keeps its children placed during fade-out.
        var footerTop by remember { mutableStateOf<Float?>(null) }
        val gapPx = with(LocalDensity.current) { 8.dp.toPx() }
        val limit = if (showPlaybackControls) footerTop?.minus(gapPx) else null
        LaunchedEffect(state.session, limit) { onSubtitleLimit(limit) }
        DisposableEffect(Unit) { onDispose { onSubtitleLimit(null) } }

        AnimatedVisibility(
            visible = state.isPauseCardVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            PlayerPauseOverlay(
                title = state.title,
                logoPath = state.logoPath,
                subtitle = state.subtitle,
                overview = state.overview,
                modifier = Modifier.fillMaxSize(),
            )
        }

        AnimatedVisibility(
            visible = showPlaybackControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(Modifier.fillMaxSize()) {
                // Scrims only behind the controls keep the middle of the picture clear.
                Box(
                    Modifier.fillMaxWidth()
                        .fillMaxHeight(.3f)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.scrim.copy(alpha = .7f),
                                    Color.Transparent,
                                )
                            )
                        )
                )
                Box(
                    Modifier.fillMaxWidth()
                        .fillMaxHeight(.5f)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.scrim.copy(alpha = .85f),
                                )
                            )
                        )
                )
                PlayerCenterControls(
                    isPlaying = state.isPlaying,
                    onRewindClick = { onAction(PlayerAction.OnSeekBackward) },
                    onPlayPauseClick = { onAction(PlayerAction.OnPlayPause) },
                    onForwardClick = { onAction(PlayerAction.OnSeekForward) },
                    modifier = Modifier.align(Alignment.Center),
                )
                PlayerBottomControls(
                    title = state.title,
                    subtitle = state.subtitle,
                    currentPositionMs = { barTarget ?: positionMs() },
                    durationMs = state.durationMs,
                    isEpisode = state.isEpisode,
                    hasPrevious = state.hasPrevious,
                    hasNext = state.hasNext,
                    playbackSpeed = state.playbackSpeed,
                    aspectMode = state.aspectMode,
                    frames = frames,
                    onScrub = { barTarget = it },
                    onScrubEnd = {
                        barTarget?.let { onAction(PlayerAction.OnSeek(it)) }
                        barTarget = null
                    },
                    onCancel = { barTarget = null },
                    onOpenFilmstrip = {
                        strip =
                            FilmstripSession(
                                positionMs().coerceIn(0, state.durationMs),
                                state.isPlaying,
                            )
                        onAction(PlayerAction.Pause)
                    },
                    onPreviousClick = { onAction(PlayerAction.OnPlayPrevious) },
                    onSeekForward90Click = {
                        val target = (positionMs() + 90_000).coerceAtMost(state.durationMs)
                        onAction(PlayerAction.OnSeek(target))
                    },
                    onSubtitleClick = {
                        onAction(PlayerAction.OnPanelChange(PlayerPanel.SUBTITLES))
                    },
                    onAudioClick = { onAction(PlayerAction.OnPanelChange(PlayerPanel.AUDIO)) },
                    onSpeedClick = { onAction(PlayerAction.OnPanelChange(PlayerPanel.SPEED)) },
                    onAspectClick = { onAction(PlayerAction.OnAspectCycle) },
                    onNextClick = { onAction(PlayerAction.OnPlayNext) },
                    onEpisodesClick = {
                        onAction(PlayerAction.OnPanelChange(PlayerPanel.EPISODES))
                    },
                    // Display only: skip buttons read the chapters in the ViewModel either way.
                    chapters = if (state.showChapters) state.chapters else emptyList(),
                    modifier =
                        Modifier.align(Alignment.BottomCenter)
                            .safeDrawingPadding()
                            .padding(start = 24.dp, end = 24.dp, bottom = 12.dp)
                            .onGloballyPositioned { footerTop = it.localToWindow(Offset.Zero).y },
                )
            }
        }

        // Independent of the controls so it stays while they auto-hide; it sits above the footer.
        val skipButton = state.skipButton
        AnimatedVisibility(
            visible =
                skipButton != null &&
                    unlocked &&
                    state.panel == PlayerPanel.NONE &&
                    state.failure == null &&
                    !state.isPauseCardVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier =
                Modifier.align(Alignment.BottomEnd)
                    .safeDrawingPadding()
                    .padding(end = 24.dp, bottom = if (showControls) 128.dp else 32.dp),
        ) {
            // Keep the last label while fading out after the segment ends.
            var shown by remember { mutableStateOf(skipButton) }
            if (skipButton != null) shown = skipButton
            shown?.let {
                PlayerSkipButton(
                    it,
                    countdown = state.skipCountdown,
                    onSkipClick = { onAction(PlayerAction.OnSkipSegment) },
                )
            }
        }

        Row(
            modifier =
                Modifier.align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .safeDrawingPadding()
                    .padding(top = 12.dp, start = 20.dp, end = 20.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedVisibility(
                visible = showPlaybackControls,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.weight(1f).padding(end = LionLayout.SpaceS),
            ) {
                PlayerTopLeading(clockTime = clockTime, onBackClick = onBack)
            }
            AnimatedVisibility(
                visible = showPlaybackControls || (showControls && state.isLocked),
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                PlayerTopActions(
                    isLocked = state.isLocked,
                    isExternalLoading = state.isExternalFallbackLoading,
                    onInfoClick = { onAction(PlayerAction.OnPanelChange(PlayerPanel.INFO)) },
                    onLockClick = { onAction(PlayerAction.OnLockChange(!state.isLocked)) },
                    onExternalClick = { onAction(PlayerAction.OnExternalFallback) },
                    onMinimizeClick = onMinimize,
                )
            }
        }

        AspectFeedback(
            mode = state.aspectMode,
            modifier =
                Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(top = 24.dp),
        )

        if (unlocked && state.panel != PlayerPanel.NONE && state.panel != PlayerPanel.EPISODES) {
            PlayerPanelHost(state = state, onAction = onAction)
        }

        // Episodes slide up from the bottom over a light scrim; playback carries on behind.
        val episodesOpen = unlocked && state.isEpisode && state.panel == PlayerPanel.EPISODES
        val closePanel = { onAction(PlayerAction.OnPanelChange(PlayerPanel.NONE)) }
        AnimatedVisibility(
            visible = episodesOpen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                Modifier.fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = .4f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = closePanel,
                    )
            )
        }
        AnimatedVisibility(
            visible = episodesOpen,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            PlayerEpisodesSheet(
                episodes = state.showEpisodes,
                season = state.episodesSeason,
                currentEpisodeId = state.episodeId,
                onSeasonSelect = { onAction(PlayerAction.OnEpisodesSeasonSelect(it)) },
                onEpisodeClick = { onAction(PlayerAction.OnEpisodeSelect(it)) },
                onDismiss = closePanel,
            )
        }

        // Slim bars at the edge opposite the finger, so the hand never covers the value.
        PlayerLevelBar(
            level = brightnessLevel,
            icon = Icons.Default.BrightnessMedium,
            contentDescription = stringResource(R.string.ui_brightness),
            modifier =
                Modifier.align(Alignment.CenterEnd).safeDrawingPadding().padding(end = 20.dp),
        )
        PlayerLevelBar(
            level = volumeLevel,
            icon =
                if ((volumeLevel ?: 1f) <= 0f) Icons.AutoMirrored.Filled.VolumeOff
                else Icons.AutoMirrored.Filled.VolumeUp,
            contentDescription = stringResource(R.string.ui_volume),
            modifier =
                Modifier.align(Alignment.CenterStart).safeDrawingPadding().padding(start = 20.dp),
        )

        state.failure?.let { failure ->
            Card(Modifier.align(Alignment.Center).safeDrawingPadding().padding(24.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text(failure.resolve(context), style = MaterialTheme.typography.bodyLarge)
                    FlowRow {
                        TextButton(onClick = { onAction(PlayerAction.Retry) }) {
                            Text(stringResource(R.string.retry))
                        }
                        TextButton(onClick = { onAction(PlayerAction.OnExternalFallback) }) {
                            Text(stringResource(R.string.open_external))
                        }
                        TextButton(onClick = onBack) { Text(stringResource(R.string.back)) }
                    }
                }
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 140.dp),
        ) { snackbarData ->
            Snackbar(
                snackbarData = snackbarHostState.currentSnackbarData ?: snackbarData,
                containerColor = LionTheme.colors.snackbar,
                contentColor = LionTheme.colors.onMedia,
                shape = RoundedCornerShape(12.dp),
            )
        }
    }
}

/** Dims the video and shows the open panel; tapping outside it closes it. */
@Composable
private fun PlayerPanelHost(state: PlayerState, onAction: (PlayerAction) -> Unit) {
    val dismiss = { onAction(PlayerAction.OnPanelChange(PlayerPanel.NONE)) }
    val scrim = MaterialTheme.colorScheme.scrim
    val isSideSheet =
        state.panel == PlayerPanel.SUBTITLES ||
            state.panel == PlayerPanel.SUBTITLE_FILES ||
            state.panel == PlayerPanel.AUDIO
    Box(
        Modifier.fillMaxSize()
            .then(
                // Side sheets darken toward their edge only, leaving the video clear on the left.
                if (isSideSheet)
                    Modifier.background(
                        Brush.horizontalGradient(
                            0f to Color.Transparent,
                            .45f to scrim.copy(alpha = .35f),
                            1f to scrim.copy(alpha = .8f),
                        )
                    )
                else
                    Modifier.background(
                        scrim.copy(alpha = if (state.panel == PlayerPanel.INFO) .8f else .4f)
                    )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = dismiss,
            )
            .safeDrawingPadding()
            .padding(16.dp)
    ) {
        // Consumes taps so a click inside a panel never reaches the dismiss scrim.
        val panelModifier =
            Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
        when (state.panel) {
            PlayerPanel.SUBTITLES ->
                SubtitlePanel(
                    tracks = state.subtitleTracks,
                    languageFilter = state.subtitleLanguageFilter,
                    delayMs = state.subtitleDelayMs,
                    scale = state.subtitleScale,
                    supportsDelay = state.supportsSubtitleDelay,
                    supportsScale = state.supportsSubtitleScale,
                    onLanguageFilter = { onAction(PlayerAction.OnSubtitleLanguageFilter(it)) },
                    onTrackSelect = { onAction(PlayerAction.SelectSubtitle(it)) },
                    onDelayChange = { onAction(PlayerAction.OnSubtitleDelayChange(it)) },
                    onDelayReset = { onAction(PlayerAction.OnSubtitleDelayReset) },
                    onScaleChange = { onAction(PlayerAction.OnSubtitleScaleChange(it)) },
                    onDismiss = dismiss,
                    modifier = panelModifier.align(Alignment.CenterEnd).sideSheet(),
                    position = state.subtitlePosition.roundToInt(),
                    supportsPosition = state.supportsSubtitlePosition,
                    onPositionChange = {
                        onAction(PlayerAction.OnSubtitlePositionChange(it.toFloat()))
                    },
                    onSubtitleFiles = {
                        onAction(PlayerAction.OnPanelChange(PlayerPanel.SUBTITLE_FILES))
                    },
                )
            PlayerPanel.SUBTITLE_FILES ->
                SubtitleFilesPanel(
                    state = state.subtitleFiles,
                    title = state.title,
                    onAction = onAction,
                    onBack = { onAction(PlayerAction.OnPanelChange(PlayerPanel.SUBTITLES)) },
                    modifier = panelModifier.align(Alignment.CenterEnd).sideSheet(),
                )
            PlayerPanel.AUDIO ->
                AudioPanel(
                    tracks = state.audioTracks,
                    delayMs = state.audioDelayMs,
                    onDelayChange = { onAction(PlayerAction.OnAudioDelayChange(it)) },
                    onDelayReset = { onAction(PlayerAction.OnAudioDelayReset) },
                    onTrackSelect = { onAction(PlayerAction.SelectAudio(it)) },
                    onDismiss = dismiss,
                    modifier = panelModifier.align(Alignment.CenterEnd).sideSheet(),
                )
            PlayerPanel.SPEED ->
                SpeedPanel(
                    speed = state.playbackSpeed,
                    onSpeedSelect = { onAction(PlayerAction.OnSpeedSelect(it)) },
                    onDismiss = dismiss,
                    modifier = panelModifier.align(Alignment.BottomCenter).widthIn(max = 520.dp),
                )
            PlayerPanel.INFO ->
                state.info?.let {
                    val view = LocalView.current
                    val hdrOutputActive by
                        remember(view) { view.hdrOutputStates() }
                            .collectAsStateWithLifecycle(initialValue = null)
                    PlayerInfoOverlay(
                        info = it,
                        hdrStatus = PlayerHdrStatus.fromReports(it.videoHasHdr, hdrOutputActive),
                        onDismiss = dismiss,
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    )
                }
            PlayerPanel.NONE,
            PlayerPanel.EPISODES -> Unit
        }
    }
}

/**
 * MX-style side sheet for audio and subtitles: full height on the right edge and at most 400dp
 * wide, so on a landscape phone the video stays visible beside it.
 */
private fun Modifier.sideSheet(): Modifier = fillMaxHeight().widthIn(max = 400.dp).fillMaxWidth()

/** Names the new aspect mode briefly after it changes; silent on first composition. */
@Composable
private fun AspectFeedback(mode: AspectMode, modifier: Modifier = Modifier) {
    var visible by remember { mutableStateOf(false) }
    var initial by remember { mutableStateOf(true) }
    LaunchedEffect(mode) {
        if (initial) {
            initial = false
            return@LaunchedEffect
        }
        visible = true
        delay(1_200)
        visible = false
    }
    androidx.compose.animation.AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.scrim.copy(alpha = .7f),
            contentColor = MaterialTheme.colorScheme.onBackground,
        ) {
            Text(
                stringResource(mode.label()),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
@androidx.annotation.OptIn(UnstableApi::class)
private fun PlayerVideoSurface(engineType: EngineType, onAttach: (ViewGroup) -> Unit) {
    // Pick video surface by engine.
    when (engineType) {
        EngineType.EXOPLAYER -> {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        layoutParams =
                            ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                    }
                },
                update = { view -> onAttach(view as ViewGroup) },
                modifier = Modifier.fillMaxSize(),
            )
        }
        EngineType.LIBVLC -> {
            AndroidView(
                factory = { ctx ->
                    VLCVideoLayout(ctx).apply {
                        layoutParams =
                            ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                    }
                },
                update = { view -> onAttach(view as ViewGroup) },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Preview(
    name = "Player unavailable",
    widthDp = 760,
    heightDp = 360,
    fontScale = 2f,
)
@Composable
private fun PlayerErrorPreview() {
    LionLibraryTheme {
        PlayerScreen(
            PlayerState(failure = UiText.Resource(R.string.file_access_error)),
            { 0L },
            {},
            {},
            {},
        )
    }
}
