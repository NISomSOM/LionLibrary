package com.singam.lionlibrary.presentation.player.engine

import android.animation.ValueAnimator
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.abs

/** The temporary clearance is independent of the viewer's position and of horizontal slides. */
internal class SubtitleLift(private val render: (Float) -> Unit) {
    var limit: Float? = null
    var pixels = 0f
        private set

    private var target = 0f
    private var animator: ValueAnimator? = null
    private val origin = IntArray(2)

    fun update(
        layer: View,
        manualY: Float,
        bottomFraction: Float = 1f - SubtitleLayout.BASE_BOTTOM_FRACTION,
    ) {
        if (layer.height <= 0) return
        val ceiling = limit
        val next =
            if (ceiling == null) 0f
            else {
                layer.getLocationInWindow(origin)
                // Window coordinates include letterboxing, pivot scaling and the current
                // translation.
                // Start from the unlifted position so repeated measurements cannot accumulate.
                val top = origin[1] - layer.translationY + manualY
                val height = layer.height * layer.scaleY
                (top + height * bottomFraction - ceiling).coerceIn(0f, height * .75f)
            }
        if (next == target || (next > 0f && abs(next - target) < 1f)) {
            render(pixels)
            return
        }
        animator?.cancel()
        target = next
        animator =
            ValueAnimator.ofFloat(pixels, next).apply {
                duration = if (next > pixels) 170 else 230
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    pixels = it.animatedValue as Float
                    render(pixels)
                }
                start()
            }
    }

    fun reset() {
        animator?.cancel()
        animator = null
        target = 0f
        pixels = 0f
        render(0f)
    }
}
