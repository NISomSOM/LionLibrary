package com.singam.lionlibrary.presentation.player.engine

import com.singam.lionlibrary.domain.model.EngineType
import kotlin.math.roundToInt

/**
 * Default size and height of Exo subtitles. Pure, so the scaling rules are unit tested.
 *
 * The size follows the picture height. The engine applies Android's caption font size preference.
 */
object SubtitleLayout {
    private const val FALLBACK_PICTURE_HEIGHT_DP = 380f
    private const val PHONE_SMALLEST_WIDTH_DP = 400f
    private const val MAX_GROWTH = 2f

    /** Gap below the subtitles at position 0, as a fraction of the video view's height. */
    const val BASE_BOTTOM_FRACTION = 0.052f
    const val VLC_SRT_BOTTOM_OFFSET_STEPS = 0.75f

    /** Each position step moves the subtitles by this fraction of the view's height. */
    const val STEP = 0.02f
    const val MIN_POSITION = -2
    const val MAX_POSITION = 15

    // VLC also renders cues authored near the top, which need room to move downward.
    fun minimumPosition(engine: EngineType): Float =
        (if (engine == EngineType.LIBVLC) -MAX_POSITION else MIN_POSITION).toFloat()

    fun constrainPosition(
        engine: EngineType,
        steps: Float,
        minimum: Float = minimumPosition(engine),
    ): Float = steps.coerceIn(minimum, MAX_POSITION.toFloat())

    fun letterboxSteps(videoHeightPx: Int, spaceBelowVideoPx: Int): Float =
        if (videoHeightPx > 0) spaceBelowVideoPx.coerceAtLeast(0) / (STEP * videoHeightPx) else 0f

    fun textSizePx(
        style: SubtitleStyle,
        pictureHeightPx: Int,
        smallestWidthDp: Int,
        density: Float,
    ): Float {
        val textHeightFraction = 1f / style.pictureHeightDivisor
        if (pictureHeightPx > 0) return pictureHeightPx * textHeightFraction
        // Before the video is measured, size against the screen's shorter side.
        val growth = (smallestWidthDp / PHONE_SMALLEST_WIDTH_DP).coerceIn(1f, MAX_GROWTH)
        val textSizeDp = FALLBACK_PICTURE_HEIGHT_DP * textHeightFraction * growth
        return ((textSizeDp * 10).roundToInt() / 10f) * density
    }

    fun translationY(steps: Float, heightPx: Int): Float = -steps * STEP * heightPx

    fun dragSteps(deltaY: Float, heightPx: Int): Float = -deltaY / (STEP * heightPx)
}
