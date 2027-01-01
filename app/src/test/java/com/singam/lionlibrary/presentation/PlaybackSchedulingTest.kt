package com.singam.lionlibrary.presentation

import com.singam.lionlibrary.presentation.player.engine.shouldHoldMovieFrame
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackSchedulingTest {
    @Test
    fun limitsOnlyEarlyNormalSpeedMovieFrames() {
        for (rate in listOf(-1f, 23.976f, 24f, 25f, 30f)) {
            assertTrue(shouldHoldMovieFrame(42_000L, 1f, rate))
            assertFalse(shouldHoldMovieFrame(26_000L, 1f, rate))
            assertFalse(shouldHoldMovieFrame(-10_000L, 1f, rate))
            for (speed in listOf(0.5f, 1.25f, 2f)) {
                assertFalse(shouldHoldMovieFrame(42_000L, speed, rate))
            }
        }
        for (rate in listOf(12f, 48f, 60f, 120f)) {
            assertFalse(shouldHoldMovieFrame(42_000L, 1f, rate))
        }
    }
}
