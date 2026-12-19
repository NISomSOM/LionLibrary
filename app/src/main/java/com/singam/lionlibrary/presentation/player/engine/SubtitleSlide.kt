package com.singam.lionlibrary.presentation.player.engine

import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Picture
import android.os.Build
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import androidx.core.animation.doOnEnd
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/** Slide only the captions. The decoder can replace the cue while the old one is moving. */
class SubtitleSlide internal constructor(private val layer: View) {
    private val easing = DecelerateInterpolator(1.25f)
    private var frame: View? = null
    private var outgoing: View? = null
    private var departure: ValueAnimator? = null
    private var arrival: ValueAnimator? = null
    private var dragging = false
    private var generation = 0
    private var incomingOffset = 0f
    private var dragOffset = 0f
    private val reveal = Runnable { cueReady() }

    internal val awaitingCue
        get() = incomingOffset != 0f

    internal fun drag(dx: Float?) {
        if (dx == null) {
            if (dragging) returnToRest()
            return
        }
        if (!dragging) {
            if (!layer.isAttachedToWindow || layer.width == 0 || layer.height == 0) return
            // A quick second swipe can catch the incoming line mid-flight. Keep its
            // remaining movement and add the finger's displacement to it.
            if (awaitingCue || (departure != null && outgoing === layer)) reset()
            generation++
            dragging = true
            capture()
        }
        val dxPx = dx / (1f + 2f * abs(dx) / layer.width)
        layer.translationX += dxPx - dragOffset
        dragOffset = dxPx
    }

    /** Start on finger-up. The lookup only decides whether to seek or spring back. */
    internal fun release(forward: Boolean): (Boolean) -> Unit {
        val token = generation
        val host = layer.parent as? ViewGroup ?: return {}
        val distance = host.width * if (forward) -0.52f else 0.52f
        arrival?.cancel()
        departure?.cancel()
        if (dragging) {
            val start = layer.translationX
            val opacity = layer.alpha
            outgoing = layer
            departure =
                ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 320
                    interpolator = easing
                    addUpdateListener {
                        val progress = it.animatedFraction
                        outgoing?.apply {
                            translationX = start + (distance - start) * progress
                            alpha = opacity * (1f - progress * progress)
                        }
                    }
                    doOnEnd {
                        clearOutgoing()
                        departure = null
                    }
                    start()
                }
        }
        dragging = false
        dragOffset = 0f
        return { found ->
            if (token == generation) {
                if (found && layer.isAttachedToWindow) commit(host, distance) else returnToRest()
            }
        }
    }

    private fun commit(host: ViewGroup, distance: Float) {
        generation++
        // Transfer the running animation to a copy at exactly the same position and
        // opacity. Never restart the easing curve when the timestamp becomes available.
        if (outgoing === layer) {
            outgoing = frame?.apply {
                layout(layer.left, layer.top, layer.right, layer.bottom)
                pivotX = layer.pivotX
                pivotY = layer.pivotY
                scaleX = layer.scaleX
                scaleY = layer.scaleY
                translationX = layer.translationX
                translationY = layer.translationY
                alpha = layer.alpha
                host.overlay.add(this)
            }
        }
        frame = null
        incomingOffset = -distance
        layer.translationX = -distance.sign * (host.width + layer.width * layer.scaleX)
        layer.removeCallbacks(reveal)
        // VLC has no cue callback. Exo normally signals immediately, with a bounded
        // fallback for streams that repeat the same cue across a seek.
        layer.postDelayed(reveal, if (layer is SurfaceView) 85L else 260L)
    }

    internal fun cueReady() {
        if (!awaitingCue) return
        layer.removeCallbacks(reveal)
        layer.translationX = incomingOffset
        incomingOffset = 0f
        layer.alpha = 0f
        animateToRest(285)
    }

    private fun returnToRest() {
        generation++
        dragging = false
        dragOffset = 0f
        frame = null
        departure?.cancel()
        animateToRest(170)
    }

    private fun animateToRest(durationMs: Long) {
        arrival?.cancel()
        val start = layer.translationX
        val opacity = layer.alpha
        arrival =
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = durationMs
                interpolator = easing
                addUpdateListener {
                    val remaining = 1f - it.animatedFraction
                    layer.translationX = start * remaining + dragOffset
                    layer.alpha = 1f - (1f - opacity) * remaining
                }
                start()
            }
    }

    internal fun reset() {
        generation++
        dragging = false
        dragOffset = 0f
        frame = null
        incomingOffset = 0f
        layer.removeCallbacks(reveal)
        arrival?.cancel()
        departure?.cancel()
        layer.translationX = 0f
        layer.alpha = 1f
        clearOutgoing()
    }

    private fun clearOutgoing() {
        outgoing
            ?.takeUnless { it === layer }
            ?.let { (layer.parent as? ViewGroup)?.overlay?.remove(it) }
        outgoing = null
    }

    private fun capture() {
        frame = null
        if (layer !is SurfaceView && Build.VERSION.SDK_INT >= 28) {
            // Record the text drawing commands instead of rasterizing and uploading
            // a screen-sized bitmap on the first frame of every drag.
            val picture = Picture()
            layer.draw(picture.beginRecording(layer.width, layer.height))
            picture.endRecording()
            frame =
                object : View(layer.context) {
                    override fun onDraw(canvas: Canvas) = canvas.drawPicture(picture)
                }
            return
        }
        val scale = minOf(1f, 1600f / layer.width, 1000f / layer.height)
        val bitmap =
            Bitmap.createBitmap(
                (layer.width * scale).roundToInt().coerceAtLeast(1),
                (layer.height * scale).roundToInt().coerceAtLeast(1),
                Bitmap.Config.ARGB_8888,
            )
        fun snapshot() {
            bitmap.prepareToDraw()
            frame =
                ImageView(layer.context).apply {
                    scaleType = ImageView.ScaleType.FIT_XY
                    setImageBitmap(bitmap)
                }
        }
        if (layer is SurfaceView) {
            val token = generation
            try {
                PixelCopy.request(
                    layer,
                    bitmap,
                    { result ->
                        if (token == generation && result == PixelCopy.SUCCESS) snapshot()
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
            snapshot()
        }
    }
}
