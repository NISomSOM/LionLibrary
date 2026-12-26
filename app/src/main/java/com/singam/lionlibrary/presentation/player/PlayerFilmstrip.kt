package com.singam.lionlibrary.presentation.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.singam.lionlibrary.R
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlinx.coroutines.flow.conflate

@Composable
private fun PreviewFrame(bitmap: ImageBitmap?, ms: Long, modifier: Modifier) {
    Box(modifier.background(Color(0xff222222)), contentAlignment = Alignment.Center) {
        // Fade in late frames once. Subsequent updates during a scrub stay immediate.
        val opacity =
            animateFloatAsState(if (bitmap == null) 0f else 1f, tween(110), label = "previewFrame")
        if (bitmap == null || opacity.value < 1f)
            Text(
                formatTime(ms),
                color = Color.LightGray,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
        if (bitmap != null)
            Image(
                bitmap,
                null,
                Modifier.fillMaxSize().graphicsLayer { alpha = opacity.value },
                contentScale = ContentScale.Crop,
            )
    }
}

@Composable
private fun SeekTime(positionMs: () -> Long) {
    Text(
        preciseTime(positionMs()),
        color = Color.White,
        style = MaterialTheme.typography.labelMedium,
        modifier =
            Modifier.background(Color.Black.copy(alpha = .8f), CircleShape)
                .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
internal fun SeekBubble(frames: SeekPreviewFrames?, ms: Long, duration: Long) {
    Column(
        Modifier.layout { measurable, constraints ->
                val preview =
                    measurable.measure(
                        constraints.copy(
                            minHeight = 0,
                            maxHeight = androidx.compose.ui.unit.Constraints.Infinity,
                        )
                    )
                val width = constraints.maxWidth
                layout(width, constraints.maxHeight) {
                    val x = (ms.toDouble() / duration * width - preview.width / 2).roundToInt()
                    preview.place(
                        x.coerceIn(0, width - preview.width),
                        constraints.maxHeight / 2 - preview.height - 12.dp.roundToPx(),
                    )
                }
            }
            .testTag("seek-preview"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (frames != null) {
            val shape = RoundedCornerShape(8.dp)
            // The bubble follows a moving target. Let the current decode finish, then
            // skip any intervening positions and decode the latest target next.
            val target by rememberUpdatedState(ms / 500 * 500)
            val image by
                produceState<ImageBitmap?>(null, frames) {
                    snapshotFlow { target }.conflate().collect { value = frames.frame(it) }
                }
            PreviewFrame(
                image,
                target,
                Modifier.width(144.dp)
                    .aspectRatio(16f / 9f)
                    .clip(shape)
                    .border(2.dp, Color.White, shape),
            )
        }
        SeekTime { ms }
    }
}

internal class FilmstripSession(val original: Long, val wasPlaying: Boolean) {
    var selected by mutableLongStateOf(original)
    private var applied = original

    fun seekTo(ms: Long, onAction: (PlayerAction) -> Unit) {
        if (applied == ms) return
        applied = ms
        onAction(PlayerAction.OnSeek(ms))
    }
}

@Composable
internal fun PlayerFilmstrip(
    strip: FilmstripSession,
    duration: Long,
    frames: SeekPreviewFrames?,
    onAction: (PlayerAction) -> Unit,
    onClose: () -> Unit,
    onSubtitleLimit: (Float?) -> Unit,
) {
    fun commit() = strip.seekTo(strip.selected, onAction)
    fun finish(cancel: Boolean) {
        if (cancel) strip.seekTo(strip.original, onAction) else commit()
        onClose()
        if (!cancel || strip.wasPlaying) onAction(PlayerAction.Play)
    }
    // One entrance per pull. Playback ticks and thumbnail arrivals never restart it.
    val entrance = remember(strip) { Animatable(0f) }
    LaunchedEffect(strip) {
        entrance.animateTo(1f, tween(260, easing = LinearOutSlowInEasing))
    }
    BackHandler { finish(true) }
    DisposableEffect(Unit) { onDispose { onSubtitleLimit(null) } }
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer {
                alpha = entrance.value
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(.35f),
                    .4f to Color.Transparent,
                    1f to Color.Black.copy(.75f),
                )
            )
            .safeDrawingPadding()
    ) {
        IconButton(
            onClick = { finish(true) },
            modifier =
                Modifier.align(Alignment.TopEnd)
                    .padding(12.dp)
                    .background(Color.Black.copy(.45f), CircleShape),
        ) {
            Icon(Icons.Default.Close, stringResource(R.string.close), tint = Color.White)
        }
        IconButton(
            onClick = { finish(false) },
            modifier =
                Modifier.align(Alignment.Center)
                    .size(64.dp)
                    .background(Color.Black.copy(.45f), CircleShape),
        ) {
            Icon(
                Icons.Default.PlayArrow,
                stringResource(R.string.play),
                Modifier.size(44.dp),
                tint = Color.White,
            )
        }
        Column(
            Modifier.align(Alignment.BottomCenter)
                .onGloballyPositioned {
                    onSubtitleLimit(it.positionInWindow().y)
                }
                // Keep the caption limit at the final position while the controls slide in.
                .graphicsLayer { translationY = 64.dp.toPx() * (1f - entrance.value) }
                .padding(bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SeekTime { strip.selected }
            PlayerSeekBar(
                { strip.selected },
                duration,
                emptyList(),
                { strip.selected = it },
                ::commit,
                Modifier.padding(horizontal = 20.dp),
            )
            FrameRow(strip, duration, frames?.let { it::frame }, ::commit)
        }
    }
}

@Composable
private fun FilmstripFrame(
    loadFrame: (suspend (Long) -> ImageBitmap?)?,
    ms: Long,
    modifier: Modifier,
) {
    // Each keyed cell has a fixed timestamp. Its job can finish after one load.
    val image =
        if (loadFrame == null) null
        else produceState<ImageBitmap?>(null, loadFrame, ms) { value = loadFrame(ms) }.value
    PreviewFrame(image, ms, modifier)
}

@Composable
internal fun FrameRow(
    strip: FilmstripSession,
    duration: Long,
    loadFrame: (suspend (Long) -> ImageBitmap?)?,
    commit: () -> Unit,
) {
    val cell = 64.dp
    val pitch = with(LocalDensity.current) { cell.roundToPx() }
    // Keep the strip under the finger. A screen spans 10% of the movie (up to 15 min),
    // retaining the original spacing for short clips when it already covers more.
    fun stepForWidth(widthPx: Int): Long {
        val minimum = (duration / 60_000).coerceIn(1, 5) * 1000
        val span = (duration / 10).coerceAtMost(15 * 60_000L)
        return maxOf(minimum, span * pitch / widthPx.coerceAtLeast(1))
    }

    val currentCommit by rememberUpdatedState(commit)
    BoxWithConstraints(
        Modifier.fillMaxWidth()
            .height(cell)
            .clipToBounds()
            .testTag("filmstrip")
            .pointerInput(strip, duration, pitch) {
                detectTapGestures { point ->
                    val step = stepForWidth(size.width)
                    strip.selected =
                        (strip.selected + (point.x - size.width / 2f) * step.toDouble() / pitch)
                            .roundToLong()
                            .coerceIn(0L, duration)
                    currentCommit()
                }
            }
            .pointerInput(strip, duration, pitch) {
                var dragPosition = 0.0
                var start = 0L
                detectHorizontalDragGestures(
                    onDragStart = {
                        start = strip.selected
                        dragPosition = start.toDouble()
                    },
                    onDragEnd = { currentCommit() },
                    onDragCancel = { strip.selected = start },
                ) { change, dx ->
                    change.consume()
                    val step = stepForWidth(size.width)
                    dragPosition =
                        (dragPosition - dx * step.toDouble() / pitch).coerceIn(
                            0.0,
                            duration.toDouble(),
                        )
                    strip.selected = dragPosition.roundToLong()
                }
            }
    ) {
        val step = stepForWidth(constraints.maxWidth)
        val center = constraints.maxWidth / 2
        // Between cell boundaries only the offset below needs the exact drag position.
        val nearest =
            remember(strip, step) { derivedStateOf { (strip.selected + step / 2) / step } }.value
        // Request the frame at the playhead first, then work outwards on both sides.
        // Keep the keyed calls in one group. Branching inside the composable loop
        // gives each position its own group, restarting retained tiles when they move.
        val times = buildList {
            for (i in 0..(center / pitch + 2) * 2) {
                val index = nearest + (if (i % 2 == 0) i / 2 else -(i + 1) / 2)
                val time = index * step
                if (time in 0..(duration + step / 2)) add(time)
            }
        }
        for (time in times) {
            key(time) {
                FilmstripFrame(
                    loadFrame,
                    time.coerceAtMost(duration - 1),
                    Modifier.offset {
                            IntOffset(
                                center - pitch / 2 +
                                    ((time - strip.selected) * pitch.toDouble() / step)
                                        .roundToInt(),
                                0,
                            )
                        }
                        .size(cell),
                )
            }
        }
        Box(
            Modifier.align(Alignment.Center)
                .width(5.dp)
                .fillMaxHeight()
                .background(Color.Black.copy(alpha = .65f))
                .padding(horizontal = 1.dp)
                .background(Color.White)
        )
    }
}
