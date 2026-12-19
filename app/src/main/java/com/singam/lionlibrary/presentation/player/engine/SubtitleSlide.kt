package com.singam.lionlibrary.presentation.player.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import kotlin.math.roundToInt

/**
 * Moves only the caption layer. Keep one transparent copy of the departing cue so the decoder can
 * replace it during the seek without losing its original styling, placement or line breaks.
 */
class SubtitleSlide internal constructor(private val layer: View) {
    private val easing = DecelerateInterpolator(1.25f)
    private var frame: Bitmap? = null
    private var outgoing: ImageView? = null
    private var dragging = false
    private var generation = 0
    private var incomingOffset = 0f
    private val reveal = Runnable { cueReady() }

    internal val awaitingCue
        get() = incomingOffset != 0f

    internal fun drag(dx: Float?) {
        if (dx == null) {
            if (dragging) release().invoke(null)
            return
        }
        if (!dragging) {
            reset()
            if (!layer.isAttachedToWindow || layer.width == 0 || layer.height == 0) return
            dragging = true
            capture()
        }
        // Resist long drags so even a full-width flick leaves some of the line in view.
        layer.translationX = dx / (1f + 2f * kotlin.math.abs(dx) / layer.width)
    }

    /** Keep the line at the release point until lookup finishes. A later drag owns a new token. */
    internal fun release(): (Boolean?) -> Unit {
        dragging = false
        val token = generation
        return { forward ->
            if (token == generation) {
                if (forward == null) {
                    generation++
                    frame = null
                    layer
                        .animate()
                        .translationX(0f)
                        .setInterpolator(easing)
                        .setDuration(170)
                        .start()
                } else commit(forward)
            }
        }
    }

    private fun commit(forward: Boolean) {
        val host = layer.parent as? ViewGroup ?: return
        if (!layer.isAttachedToWindow || layer.width == 0) return
        layer.animate().cancel()
        generation++
        clearOutgoing()
        val direction = if (forward) 1f else -1f
        val distance = host.width * .52f
        frame?.let { bitmap ->
            val copy =
                ImageView(layer.context).apply {
                    scaleType = ImageView.ScaleType.FIT_XY
                    setImageBitmap(bitmap)
                    layout(layer.left, layer.top, layer.right, layer.bottom)
                    pivotX = layer.pivotX
                    pivotY = layer.pivotY
                    scaleX = layer.scaleX
                    scaleY = layer.scaleY
                    translationX = layer.translationX
                    translationY = layer.translationY
                }
            outgoing = copy
            host.overlay.add(copy)
            copy
                .animate()
                .translationX(direction * distance)
                .alpha(0f)
                .setInterpolator(easing)
                .setDuration(310)
                .withEndAction {
                    host.overlay.remove(copy)
                    outgoing = null
                }
                .start()
        }
        frame = null
        incomingOffset = -direction * distance
        // Keep the native surface alive and outside the picture until its new cue is ready.
        layer.translationX = -direction * (host.width + layer.width * layer.scaleX)
        layer.removeCallbacks(reveal)
        // VLC has no cue callback. Exo normally signals immediately, with a bounded fallback
        // for streams that repeat the same cue across a seek.
        layer.postDelayed(reveal, if (layer is SurfaceView) 85L else 260L)
    }

    internal fun cueReady() {
        if (!awaitingCue) return
        layer.removeCallbacks(reveal)
        layer.translationX = incomingOffset
        incomingOffset = 0f
        layer.alpha = 0f
        layer.animate().translationX(0f).alpha(1f).setInterpolator(easing).setDuration(285).start()
    }

    internal fun reset() {
        generation++
        dragging = false
        frame = null
        incomingOffset = 0f
        layer.removeCallbacks(reveal)
        layer.animate().cancel()
        layer.translationX = 0f
        layer.alpha = 1f
        clearOutgoing()
    }

    private fun clearOutgoing() {
        outgoing?.let {
            it.animate().cancel()
            (layer.parent as? ViewGroup)?.overlay?.remove(it)
        }
        outgoing = null
    }

    private fun capture() {
        // Cap transient storage even on a 4K screen. Never copy video pixels.
        val scale = minOf(1f, 1600f / layer.width, 1000f / layer.height)
        val bitmap =
            Bitmap.createBitmap(
                (layer.width * scale).roundToInt().coerceAtLeast(1),
                (layer.height * scale).roundToInt().coerceAtLeast(1),
                Bitmap.Config.ARGB_8888,
            )
        if (layer is SurfaceView) {
            val token = generation
            try {
                PixelCopy.request(
                    layer,
                    bitmap,
                    { result ->
                        if (token == generation && result == PixelCopy.SUCCESS) frame = bitmap
                        else bitmap.recycle()
                    },
                    layer.handler,
                )
            } catch (_: IllegalArgumentException) {
                bitmap.recycle()
            }
        } else {
            val canvas = Canvas(bitmap)
            canvas.scale(scale, scale)
            layer.draw(canvas)
            frame = bitmap
        }
    }
}
