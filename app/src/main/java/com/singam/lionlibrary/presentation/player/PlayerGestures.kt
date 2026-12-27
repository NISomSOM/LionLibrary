package com.singam.lionlibrary.presentation.player

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import com.singam.lionlibrary.domain.model.PlayerGesturePreferences
import com.singam.lionlibrary.presentation.player.engine.DialogueStep
import com.singam.lionlibrary.presentation.player.engine.SubtitleHit

/** What the player does with a recognised gesture. Implemented by the player screen. */
@Stable
internal interface PlayerGestureHandler {
    fun onPictureTapped() {}

    fun onTap()

    /** Double tap: the left/right thirds seek, the centre third pauses or resumes. */
    fun onDoubleTap(zone: GestureZone)

    /** Finger held still for the long-press timeout; [onHoldEnd] follows on release. */
    fun onHoldStart()

    fun onHoldEnd()

    fun onSeekDragStart()

    /** Total horizontal travel since the drag started, in pixels of a [widthPx]-wide surface. */
    fun onSeekDrag(totalDxPx: Float, widthPx: Float)

    fun onSeekDragEnd()

    fun testSubtitleTouch(position: Offset, onResult: (SubtitleHit?) -> Unit)

    fun onDialogueDrag(offsetPx: Float?)

    fun onDialogueSwipe(step: DialogueStep)

    fun onSubtitleDrag(deltaY: Float, subtitleHeightPx: Int)

    /** Vertical drag in the left or right third; [deltaLevel] is the change since the last call. */
    fun onLevelDrag(zone: GestureZone, deltaLevel: Float)

    fun onLevelDragEnd(zone: GestureZone)

    /** A drag up in the centre third: pulls up the episodes sheet (shows only). */
    fun onSwipeUp()
}

private class SubtitleTouch(down: Offset, handler: PlayerGestureHandler) {
    var pending = true
        private set

    var hit: SubtitleHit? = null
        private set

    init {
        handler.testSubtitleTouch(down) {
            hit = it
            pending = false
        }
    }
}

private sealed interface Start {
    data object Tap : Start

    data object Hold : Start

    data class Drag(val axis: DragAxis, val origin: Offset) : Start

    data object Cancelled : Start
}

/**
 * One handler for every touch on the video, replacing separate per-third detectors:
 * - tap toggles controls; double tap seeks on the left/right thirds and pauses/resumes in the
 *   centre (the second touch must be a tap in the same third. A swipe still seeks);
 * - holding still plays at 2x until release (never while moving or locked);
 * - a drag starting on a subtitle moves it vertically or steps one dialogue horizontally;
 * - a horizontal drag seeks; elsewhere, vertical drags change brightness (left) or volume (right);
 *   in the centre third, a drag up pulls up the episodes sheet;
 * - drags that start inside system edges/bars ([exclusion]) are left to the system.
 *
 * When [locked], only taps are recognised (they reveal the unlock button).
 */
internal fun Modifier.playerGestures(
    locked: Boolean,
    gestures: PlayerGesturePreferences,
    exclusion: () -> GestureExclusion,
    handler: PlayerGestureHandler,
): Modifier =
    pointerInput(locked, gestures, handler) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (locked) {
                if (waitForUpOrCancellation() != null) handler.onTap()
                return@awaitEachGesture
            }
            val subtitle = SubtitleTouch(down.position, handler)
            val start = start(down, gestures.holdForDoubleSpeed)
            if (start != Start.Tap) {
                follow(down, start, exclusion(), handler, subtitle, gestures.swipeSeek)
                return@awaitEachGesture
            }
            handler.onPictureTapped()
            val zone = PlayerGestureMath.zoneOf(down.position.x, size.width.toFloat())
            val doubleTapEnabled =
                when (zone) {
                    GestureZone.LEFT -> gestures.doubleTapSeekBackward
                    GestureZone.CENTER -> true
                    GestureZone.RIGHT -> gestures.doubleTapSeekForward
                }
            if (!doubleTapEnabled) {
                handler.onTap()
                return@awaitEachGesture
            }
            // Wait for a second tap where double-tap actions are available.
            val second =
                withTimeoutOrNull(viewConfiguration.doubleTapTimeoutMillis) {
                    awaitFirstDown(requireUnconsumed = false)
                }
            if (second == null) {
                handler.onTap()
                return@awaitEachGesture
            }
            // Only a second tap makes a double tap. A swipe or hold that starts right after a
            // tap is its own gesture, so seeking never pauses or jumps 10 s instead.
            val secondSubtitle = SubtitleTouch(second.position, handler)
            val secondStart = start(second, gestures.holdForDoubleSpeed)
            if (secondStart == Start.Tap) {
                if (PlayerGestureMath.zoneOf(second.position.x, size.width.toFloat()) == zone)
                    handler.onDoubleTap(zone)
                else handler.onTap()
            } else
                follow(
                    second,
                    secondStart,
                    exclusion(),
                    handler,
                    secondSubtitle,
                    gestures.swipeSeek,
                )
        }
    }

/** Classifies the touch that began with [down]; staying still past the long-press timeout holds. */
private suspend fun AwaitPointerEventScope.start(
    down: PointerInputChange,
    holdEnabled: Boolean,
): Start {
    val holdTimeout = viewConfiguration.longPressTimeoutMillis
    if (!holdEnabled) return classify(down, holdTimeout)
    return withTimeoutOrNull(holdTimeout) { classify(down, holdTimeout) } ?: Start.Hold
}

/** Runs a hold or drag that began with [down] until the finger lifts. */
private suspend fun AwaitPointerEventScope.follow(
    down: PointerInputChange,
    start: Start,
    exclusion: GestureExclusion,
    handler: PlayerGestureHandler,
    subtitle: SubtitleTouch,
    swipeSeekEnabled: Boolean,
) {
    val width = size.width.toFloat()
    val height = size.height.toFloat()
    val zone = PlayerGestureMath.zoneOf(down.position.x, width)
    when (start) {
        Start.Tap,
        Start.Cancelled -> Unit
        Start.Hold -> {
            handler.onHoldStart()
            try {
                trackUntilUp(down.id) {}
            } finally {
                handler.onHoldEnd()
            }
        }
        is Start.Drag ->
            when {
                PlayerGestureMath.startsInSystemZone(
                    down.position.x,
                    down.position.y,
                    width,
                    height,
                    exclusion,
                ) -> trackUntilUp(down.id) {}
                start.axis == DragAxis.HORIZONTAL && !swipeSeekEnabled -> Unit
                dragSubtitle(down, start, subtitle, handler) -> Unit
                start.axis == DragAxis.HORIZONTAL -> {
                    handler.onSeekDragStart()
                    try {
                        trackUntilUp(down.id) { position ->
                            handler.onSeekDrag(position.x - start.origin.x, width)
                        }
                    } finally {
                        handler.onSeekDragEnd()
                    }
                }
                zone == GestureZone.CENTER -> {
                    var pulledUp = false
                    trackUntilUp(down.id) { position ->
                        if (
                            !pulledUp &&
                                PlayerGestureMath.isEpisodesSwipe(
                                    position.y - down.position.y,
                                    height,
                                )
                        ) {
                            pulledUp = true
                            handler.onSwipeUp()
                        }
                    }
                }
                else -> {
                    var last = start.origin.y
                    try {
                        trackUntilUp(down.id) { position ->
                            handler.onLevelDrag(
                                zone,
                                PlayerGestureMath.levelDelta(position.y - last, height),
                            )
                            last = position.y
                        }
                    } finally {
                        handler.onLevelDragEnd(zone)
                    }
                }
            }
    }
}

/** Returns true once this drag belongs to the subtitles (or ended while the sample was pending). */
private suspend fun AwaitPointerEventScope.dragSubtitle(
    down: PointerInputChange,
    drag: Start.Drag,
    subtitle: SubtitleTouch,
    handler: PlayerGestureHandler,
): Boolean {
    var current = drag.origin
    if (subtitle.pending) {
        // A native subtitle surface reports its pixels asynchronously. Keep the latest movement
        // while it completes, with a short deadline so an ordinary swipe isn't held up.
        val active =
            withTimeoutOrNull(40L) {
                while (subtitle.pending) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                    if (change == null || !change.pressed || change.isConsumed)
                        return@withTimeoutOrNull false
                    current = change.position
                    change.consume()
                }
                true
            }
        if (active == false) return true
    }
    val hit = subtitle.hit ?: return false
    if (drag.axis == DragAxis.HORIZONTAL) {
        var released = false
        try {
            if (!hit.inGap) handler.onDialogueDrag(current.x - down.position.x)
            var dx: Float
            do {
                val change = awaitPointerEvent().changes.singleOrNull() ?: return true
                if (change.id != down.id || change.isConsumed) return true
                dx = change.position.x - down.position.x
                change.consume()
                if (!hit.inGap) handler.onDialogueDrag(dx)
            } while (change.pressed)
            if (kotlin.math.abs(dx) >= 2 * viewConfiguration.touchSlop) {
                handler.onDialogueSwipe(
                    when {
                        dx < 0f -> DialogueStep.NEXT
                        hit.inGap -> DialogueStep.LAST_STARTED
                        else -> DialogueStep.PREVIOUS
                    }
                )
                released = true
            }
        } finally {
            if (!released && !hit.inGap) handler.onDialogueDrag(null)
        }
        return true
    }
    val height = hit.dragHeightPx ?: return false
    handler.onSubtitleDrag(current.y - down.position.y, height)
    var lastY = current.y
    trackUntilUp(down.id) { position ->
        handler.onSubtitleDrag(position.y - lastY, height)
        lastY = position.y
    }
    return true
}

/** Waits until the pointer lifts (tap) or moves past the slop with a clear direction (drag). */
private suspend fun AwaitPointerEventScope.classify(
    down: PointerInputChange,
    holdTimeout: Long,
): Start {
    val slop = viewConfiguration.touchSlop
    while (true) {
        val change =
            awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return Start.Cancelled
        val offset = change.position - down.position
        val axis = PlayerGestureMath.axisFor(offset.x, offset.y, slop)
        if (!change.pressed) {
            // A flick that lifts before any move past the slop was reported is not a tap.
            val moved = axis != null || offset.getDistance() > slop
            val held = change.uptimeMillis - down.uptimeMillis >= holdTimeout
            return if (change.isConsumed || moved || held) Start.Cancelled else Start.Tap
        }
        if (axis != null) {
            change.consume()
            return Start.Drag(axis, change.position)
        }
    }
}

/** Consumes movement of [id] until it lifts or is cancelled, reporting each new position. */
private suspend fun AwaitPointerEventScope.trackUntilUp(id: PointerId, onMove: (Offset) -> Unit) {
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == id } ?: return
        if (!change.pressed) return
        if (change.positionChange() != Offset.Zero) {
            onMove(change.position)
            change.consume()
        }
    }
}
