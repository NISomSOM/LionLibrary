package com.singam.lionlibrary.presentation.player.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.os.Handler
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.View
import kotlin.math.ceil
import kotlin.math.floor

/** Only touching actual lettering enables vertical repositioning. */
data class SubtitleHit(val dragHeightPx: Int? = null, val inGap: Boolean = false)

/** Follow the actual caption layer, including letterboxing, scaling and vertical adjustments. */
internal fun View.inSubtitleBand(
    windowX: Float,
    windowY: Float,
    textScale: Float = 1f,
    liftPx: Float = 0f,
): Boolean {
    if (!isShown || width <= 0 || height <= 0) return false
    val origin = IntArray(2)
    getLocationInWindow(origin)
    // The caption slides horizontally, even completely offscreen while a seek decodes.
    // Keep the navigation band over the picture for the next swipe.
    val x = windowX - origin[0] + translationX
    val y = windowY - origin[1]
    val h = height * scaleY
    val bottom = h * (1f - SubtitleLayout.BASE_BOTTOM_FRACTION) - liftPx
    val line = maxOf(h * .07f * textScale, 24f * resources.displayMetrics.density)
    return x in 0f..(width * scaleX) && y in (bottom - 2 * line)..(bottom + line * .5f)
}

/** Sample only the subtitle layer so a gesture on the picture keeps its usual meaning. */
internal fun View.hitsSubtitle(windowX: Float, windowY: Float): Boolean {
    val region = subtitleRegion(windowX, windowY) ?: return false
    val sample = Bitmap.createBitmap(region.width(), region.height(), Bitmap.Config.ARGB_8888)
    try {
        val canvas = Canvas(sample)
        canvas.translate(-region.left.toFloat(), -region.top.toFloat())
        draw(canvas)
        return sample.hasInk(Rect(0, 0, sample.width, sample.height))
    } finally {
        sample.recycle()
    }
}

/** libVLC draws into a separate transparent surface. Copy a small image only at touch-down. */
internal fun SurfaceView.testSubtitlePixels(
    windowX: Float,
    windowY: Float,
    handler: Handler,
    onResult: (SubtitleHit?) -> Unit,
) {
    val band = inSubtitleBand(windowX, windowY)
    val gap = if (band) SubtitleHit(inGap = true) else null
    val region = subtitleRegion(windowX, windowY)
    if (region == null || !holder.surface.isValid) {
        onResult(gap)
        return
    }
    val viewWidth = width
    val viewHeight = height
    val sampleSize = 192
    val sample = Bitmap.createBitmap(sampleSize, sampleSize, Bitmap.Config.ARGB_8888)
    val scaled =
        Rect(
            region.left * sampleSize / viewWidth,
            region.top * sampleSize / viewHeight,
            ceil(region.right * sampleSize.toFloat() / viewWidth).toInt(),
            ceil(region.bottom * sampleSize.toFloat() / viewHeight).toInt(),
        )
    try {
        PixelCopy.request(
            this,
            sample,
            { result ->
                val hit =
                    when {
                        result != PixelCopy.SUCCESS || !sample.hasTransparentCorner() -> gap
                        sample.hasInk(scaled) -> SubtitleHit(viewHeight)
                        !band -> null
                        sample.hasInk(Rect(0, 0, sampleSize, sampleSize)) -> SubtitleHit()
                        else -> gap
                    }
                sample.recycle()
                onResult(hit)
            },
            handler,
        )
    } catch (_: IllegalArgumentException) {
        // The surface can be destroyed between the validity check and the request.
        sample.recycle()
        onResult(gap)
    }
}

/** A blank surface keeps the usual navigation band. Never lift an upper caption. */
internal fun SurfaceView.readSubtitleBottom(handler: Handler, result: (Float?) -> Unit) {
    val size = 128
    val sample = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    try {
        PixelCopy.request(
            this,
            sample,
            { status ->
                val bottom =
                    if (status == PixelCopy.SUCCESS && sample.hasTransparentCorner()) {
                        val pixels = IntArray(size * size)
                        sample.getPixels(pixels, 0, size, 0, 0, size, size)
                        val last = pixels.indexOfLast { Color.alpha(it) >= 32 }
                        when {
                            last < 0 -> null
                            last < pixels.size / 2 -> 0f
                            else -> (last / size + 1) / size.toFloat()
                        }
                    } else null
                sample.recycle()
                result(bottom)
            },
            handler,
        )
    } catch (_: IllegalArgumentException) {
        sample.recycle()
        result(null)
    }
}

private fun View.subtitleRegion(windowX: Float, windowY: Float): Rect? {
    if (!isShown || width == 0 || height == 0 || scaleX <= 0f || scaleY <= 0f) return null
    val origin = IntArray(2)
    getLocationInWindow(origin)
    val x = (windowX - origin[0]) / scaleX
    val y = (windowY - origin[1]) / scaleY
    if (x < 0 || x >= width || y < 0 || y >= height) return null
    // Allow for the spaces between letters and a finger's imprecise point of contact.
    val touchRadius = 12f * resources.displayMetrics.density
    return Rect(
        floor(x - touchRadius / scaleX).toInt().coerceAtLeast(0),
        floor(y - touchRadius / scaleY).toInt().coerceAtLeast(0),
        ceil(x + touchRadius / scaleX).toInt().coerceAtMost(width),
        ceil(y + touchRadius / scaleY).toInt().coerceAtMost(height),
    )
}

private fun Bitmap.hasInk(region: Rect): Boolean {
    for (y in region.top until region.bottom) {
        for (x in region.left until region.right) {
            if (Color.alpha(getPixel(x, y)) >= 32) return true
        }
    }
    return false
}

// A surface without an alpha channel cannot distinguish subtitle pixels from its background.
private fun Bitmap.hasTransparentCorner(): Boolean =
    Color.alpha(getPixel(0, 0)) < 32 ||
        Color.alpha(getPixel(width - 1, 0)) < 32 ||
        Color.alpha(getPixel(0, height - 1)) < 32 ||
        Color.alpha(getPixel(width - 1, height - 1)) < 32
