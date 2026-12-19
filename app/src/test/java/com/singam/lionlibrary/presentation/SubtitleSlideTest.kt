package com.singam.lionlibrary.presentation

import android.app.Activity
import android.app.Application
import android.os.Looper
import android.widget.FrameLayout
import android.widget.TextView
import com.singam.lionlibrary.presentation.player.engine.SubtitleLift
import com.singam.lionlibrary.presentation.player.engine.SubtitleSlide
import com.singam.lionlibrary.presentation.player.engine.inSubtitleBand
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
@LooperMode(LooperMode.Mode.PAUSED)
class SubtitleSlideTest {
    private val activity = Robolectric.buildActivity(Activity::class.java).setup()
    private val host = FrameLayout(activity.get())
    private val layer =
        TextView(activity.get()).apply {
            text = "A line of dialogue"
            translationY = -40f
        }
    private val slide = SubtitleSlide(layer)

    init {
        activity.get().setContentView(host)
        host.addView(layer)
        host.layout(0, 0, 800, 400)
        layer.layout(0, 0, 800, 400)
    }

    @After
    fun close() {
        slide.reset()
        activity.pause().stop().destroy()
    }

    @Test
    fun incomingLineEntersFromTheOppositeSideAndKeepsItsHeight() {
        for (direction in listOf(1f, -1f)) {
            slide.drag(direction * 150)
            assertTrue(layer.translationX * direction > 0)
            val releasedX = layer.translationX
            val settle = slide.release(direction < 0f)
            shadowOf(Looper.getMainLooper()).idleFor(80, TimeUnit.MILLISECONDS)
            assertTrue((layer.translationX - releasedX) * direction > 0f)
            settle(true)
            assertTrue(slide.awaitingCue)
            slide.cueReady()
            assertTrue(layer.translationX * direction < 0)
            shadowOf(Looper.getMainLooper()).idleFor(600, TimeUnit.MILLISECONDS)
            assertAtRest()
        }
    }

    @Test
    fun aSecondSwipeMovesTheIncomingLineFromItsCurrentPosition() {
        slide.drag(-120f)
        slide.release(true).invoke(true)
        slide.cueReady()
        val before = layer.translationX
        assertTrue(before > 40f)
        slide.drag(-30f)
        assertTrue(layer.translationX in (before - 30f)..before)
        shadowOf(Looper.getMainLooper()).idleFor(350, TimeUnit.MILLISECONDS)
        assertTrue(layer.translationX in -30f..-25f)
        slide.drag(null)
        shadowOf(Looper.getMainLooper()).idleFor(350, TimeUnit.MILLISECONDS)
        assertAtRest()
    }

    @Test
    fun aMissingDestinationReturnsSmoothlyEvenAfterTheLineFadedOut() {
        slide.drag(120f)
        val settle = slide.release(false)
        shadowOf(Looper.getMainLooper()).idleFor(400, TimeUnit.MILLISECONDS)
        assertEquals(0f, layer.alpha, .01f)
        settle(false)
        assertEquals(0f, layer.alpha, .01f)
        shadowOf(Looper.getMainLooper()).idleFor(350, TimeUnit.MILLISECONDS)
        assertAtRest()
    }

    @Test
    fun navigationBandStaysOverThePictureWhileTheLineMoves() {
        val location = IntArray(2)
        layer.getLocationInWindow(location)
        val x = location[0] + 400f
        val y = location[1] + 350f
        for (forward in listOf(true, false)) {
            slide.drag(if (forward) -150f else 150f)
            slide.release(forward).invoke(true)
            assertTrue(layer.inSubtitleBand(x, y))
            assertFalse(layer.inSubtitleBand(x, y - 150f))
            slide.cueReady()
            assertTrue(layer.inSubtitleBand(x, y))
            slide.reset()
        }
    }

    @Test
    fun liftFollowsTheMeasuredFooterAndRestoresManualHeightWithoutAccumulation() {
        shadowOf(Looper.getMainLooper()).idleFor(100, TimeUnit.MILLISECONDS)
        val base = layer.translationY
        val origin = IntArray(2)
        layer.getLocationInWindow(origin)
        val bottom = origin[1] + layer.height * .948f
        val lift = SubtitleLift { layer.translationY = base - it }
        fun measure(limit: Float?, fraction: Float = .948f) {
            lift.limit = limit
            lift.update(layer, base, fraction)
            shadowOf(Looper.getMainLooper()).idleFor(350, TimeUnit.MILLISECONDS)
        }
        measure(bottom + 20f)
        assertEquals(base, layer.translationY, .01f)
        repeat(3) {
            measure(bottom - 50f)
            assertEquals(base - 50f, layer.translationY, .1f)
        }
        measure(bottom - 80f)
        assertEquals(base - 80f, layer.translationY, .1f)
        measure(bottom - 80f, .2f)
        assertEquals(base, layer.translationY, .1f)
        measure(bottom - 50f)
        measure(null)
        assertAtRest()
    }

    @Test
    fun paddingMovesTheEmptySwipeBandEvenWhileTheLayerSlides() {
        val origin = IntArray(2)
        layer.getLocationInWindow(origin)
        val x = origin[0] + 400f
        val y = origin[1] + 355f
        slide.drag(-150f)
        assertTrue(layer.inSubtitleBand(x, y))
        assertFalse(layer.inSubtitleBand(x, y, liftPx = 100f))
        assertTrue(layer.inSubtitleBand(x, y - 100f, liftPx = 100f))
    }

    @Test
    fun abortAndDetachNeverLeaveSubtitlesOffscreen() {
        slide.drag(160f)
        slide.drag(null)
        shadowOf(Looper.getMainLooper()).idleFor(350, TimeUnit.MILLISECONDS)
        assertAtRest()
        slide.drag(-120f)
        slide.release(true).invoke(true)
        slide.reset()
        slide.cueReady()
        assertAtRest()
    }

    @Test
    fun aLateLookupCannotInterruptANewDrag() {
        slide.drag(140f)
        val stale = slide.release(false)
        slide.drag(-70f)
        stale(true)
        assertFalse(slide.awaitingCue)
        assertTrue(layer.translationX < 0)
        slide.release(true).invoke(false)
        shadowOf(Looper.getMainLooper()).idleFor(350, TimeUnit.MILLISECONDS)
        assertAtRest()
    }

    private fun assertAtRest() {
        assertFalse(slide.awaitingCue)
        assertEquals(0f, layer.translationX, .01f)
        assertEquals(1f, layer.alpha, .01f)
        assertEquals(-40f, layer.translationY, .01f)
    }
}
