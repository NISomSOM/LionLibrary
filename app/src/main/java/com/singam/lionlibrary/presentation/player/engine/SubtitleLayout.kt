package com.singam.lionlibrary.presentation.player.engine

import com.singam.lionlibrary.domain.model.EngineType
import kotlin.math.roundToInt

/**
 * Default size and height of Exo subtitles. Pure, so the scaling rules are unit tested.
 *
 * The size was a fixed 18 sp, tuned on a phone, which looked small on a tablet. It now grows with
 * the screen's shorter side (smallest width): phones keep 18 sp, a 600 dp tablet gets about 27 sp
 * and a large tablet up to 36 sp. Staying in sp keeps the system font size setting in effect.
 */
object SubtitleLayout {
    const val BASE_SP = 18f
    private const val PHONE_SMALLEST_WIDTH_DP = 400f
    private const val MAX_GROWTH = 2f

    /** Gap below the subtitles at position 0, as a fraction of the video view's height. */
    const val BASE_BOTTOM_FRACTION = 0.04f

    /** Each position step moves the subtitles by this fraction of the view's height. */
    const val STEP = 0.02f
    const val MIN_POSITION = -2
    const val MAX_POSITION = 15

    fun constrainPosition(engine: EngineType, steps: Int): Int {
        // VLC also renders cues authored near the top, which need room to move downward.
        val minimum = if (engine == EngineType.LIBVLC) -MAX_POSITION else MIN_POSITION
        return steps.coerceIn(minimum, MAX_POSITION)
    }

    /** Text size in sp at 100% for a screen whose shorter side is [smallestWidthDp]. */
    fun baseTextSp(smallestWidthDp: Int): Float {
        if (smallestWidthDp <= 0) return BASE_SP
        val growth = (smallestWidthDp / PHONE_SMALLEST_WIDTH_DP).coerceIn(1f, MAX_GROWTH)
        return (BASE_SP * growth * 10).roundToInt() / 10f
    }

    /** Bottom padding fraction for a position in steps; never below the view's bottom edge. */
    fun bottomFraction(steps: Int): Float =
        (BASE_BOTTOM_FRACTION + steps.coerceIn(MIN_POSITION, MAX_POSITION) * STEP).coerceAtLeast(0f)
}
