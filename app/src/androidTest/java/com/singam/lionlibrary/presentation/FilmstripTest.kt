package com.singam.lionlibrary.presentation

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.core.content.FileProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.singam.lionlibrary.R
import com.singam.lionlibrary.presentation.player.*
import com.singam.lionlibrary.ui.theme.LionLibraryTheme
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class FilmstripTest {
    @get:Rule val compose = createComposeRule()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private lateinit var back: OnBackPressedDispatcher
    private val actions = mutableListOf<PlayerAction>()
    private val bar
        get() = compose.onNodeWithContentDescription(context.getString(R.string.cd_seek_bar))

    private val footer
        get() = compose.onNodeWithTag("player-footer")

    private val row
        get() = compose.onNodeWithTag("filmstrip")

    private fun player(path: String? = null, playing: Boolean = false, durationMs: Long = 30_000L) {
        compose.setContent {
            back = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
            LionLibraryTheme {
                PlayerScreen(
                    state =
                        PlayerState(durationMs = durationMs, isPlaying = playing, videoPath = path),
                    positionMs = { 10000L },
                    videoSurface = {},
                    onAction = { actions.add(it) },
                    onBack = {},
                )
            }
        }
    }

    @Test
    fun filmstripRisesIntoPlaceWithoutSeeking() {
        player()
        compose.mainClock.autoAdvance = false
        try {
            footer.performTouchInput { swipeUp() }
            fun topAfter(ms: Long): Float {
                compose.mainClock.advanceTimeBy(ms)
                return row.fetchSemanticsNode().positionInRoot.y
            }
            val early = topAfter(64)
            val middle = topAfter(80)
            val settled = topAfter(240)
            assertTrue("Filmstrip Y: $early, $middle, $settled", early > middle && middle > settled)
            assertEquals(settled, topAfter(100), .5f)
            compose.runOnIdle { assertEquals(listOf(PlayerAction.Pause), actions) }
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test
    fun localFramesAndScrubbingOnlySeekOnRelease() {
        val dir = File(context.cacheDir, "playback-fixtures").apply { mkdirs() }
        val file = File(dir, "preview.mp4")
        try {
            instrumentation.context.assets.open("dialogue/lines.mp4").use { input ->
                file.outputStream().use { input.copyTo(it) }
            }
            val uri =
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.playback-fixtures",
                    file,
                )
            runBlocking {
                val frames = SeekPreviewFrames(context, uri)
                try {
                    val first = frames.frame(1000)
                    assertNotNull(first)
                    assertSame(first, frames.frame(1000))
                } finally {
                    frames.release()
                }
            }
            player(uri.toString())
            bar.performTouchInput {
                down(center)
                moveTo(Offset(width * .75f, centerY))
            }
            compose.onNodeWithTag("seek-preview").assertExists()
            compose.runOnIdle { assertTrue(actions.none { it is PlayerAction.OnSeek }) }
            bar.performTouchInput { up() }
            compose.onNodeWithTag("seek-preview").assertDoesNotExist()
            compose.runOnIdle {
                assertEquals(
                    listOf(PlayerAction.OnSeek(22500)),
                    actions.filterIsInstance<PlayerAction.OnSeek>(),
                )
            }
            footer.performTouchInput { swipeUp() }
            row.assertIsDisplayed()
        } finally {
            file.delete()
        }
    }

    @Test
    fun pullUpAnchorsAtPlaybackThenCancelRestoresPositionAndPlayState() {
        player(playing = true)
        footer.performTouchInput { swipe(center, center - Offset(0f, height * 2f)) }
        row.assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(
                listOf(PlayerAction.Pause),
                actions,
            )
        }
        row.performTouchInput { swipeLeft() }
        compose.runOnIdle { assertTrue((actions.last() as PlayerAction.OnSeek).positionMs > 10000) }
        compose.onNodeWithContentDescription(context.getString(R.string.close)).performClick()
        row.assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(listOf(PlayerAction.OnSeek(10000), PlayerAction.Play), actions.takeLast(2))
        }
    }

    @Test
    fun pullFromGapDoesNotScrubOrChangePausedPosition() {
        player()
        bar.performTouchInput {
            down(Offset(width * .8f, height * .9f))
            moveBy(Offset(0f, -height * .25f))
        }
        compose.onNodeWithTag("seek-preview").assertDoesNotExist()
        compose.runOnIdle { assertTrue(actions.isEmpty()) }
        bar.performTouchInput {
            moveBy(Offset(0f, -height.toFloat()))
            up()
        }
        row.assertIsDisplayed()
        compose.runOnIdle { back.onBackPressed() }
        row.assertDoesNotExist()
        compose.runOnIdle { assertEquals(listOf(PlayerAction.Pause), actions) }
    }

    @Test
    fun verticalSwipeStartingOnTrackDoesNotOpenOrSeek() {
        player()
        bar.performTouchInput { swipe(center, center - Offset(0f, height * 2f)) }
        row.assertDoesNotExist()
        compose.runOnIdle {
            assertTrue(actions.none { it is PlayerAction.OnSeek || it == PlayerAction.Pause })
        }
    }

    @Test
    fun pullFromButtonOpensFilmstripWithoutFiringButtonAndTapStillWorks() {
        player()
        val button = compose.onNodeWithText(context.getString(R.string.ui_90s))
        button.performTouchInput { swipe(center, center - Offset(0f, height * 3f)) }
        row.assertIsDisplayed()
        compose.runOnIdle { back.onBackPressed() }
        compose.runOnIdle { assertEquals(listOf(PlayerAction.Pause), actions) }
        button.performTouchInput { click() }
        compose.runOnIdle { assertEquals(PlayerAction.OnSeekBy(90_000L), actions.last()) }
    }

    @Test
    fun horizontalDragOnTrackKeepsSeekingEvenIfFingerMovesUp() {
        player()
        bar.performTouchInput {
            down(center)
            moveTo(Offset(width * .75f, centerY))
            moveTo(Offset(width * .75f, -height.toFloat()))
            up()
        }
        row.assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(
                listOf(PlayerAction.OnSeek(22500)),
                actions.filterIsInstance<PlayerAction.OnSeek>(),
            )
        }
    }

    @Test
    fun movieSwipeCoversTenPercentPerScreenAndReversesCleanly() {
        player(durationMs = 120 * 60_000L)
        footer.performTouchInput { swipeUp() }
        row.performTouchInput {
            swipe(Offset(width * .95f, centerY), Offset(width * .05f, centerY))
        }
        compose.runOnIdle {
            val advance =
                actions.filterIsInstance<PlayerAction.OnSeek>().single().positionMs - 10_000L
            // 90% of a screen is 10m48s before subtracting the gesture touch slop.
            assertTrue("Advanced by $advance ms", advance in 600_000L..650_000L)
        }
        row.performTouchInput {
            swipe(Offset(width * .05f, centerY), Offset(width * .95f, centerY))
        }
        compose.runOnIdle {
            val seeks = actions.filterIsInstance<PlayerAction.OnSeek>()
            assertEquals(2, seeks.size)
            assertEquals(10_000L, seeks.last().positionMs)
        }
    }

    @Test
    fun longMovieTapUsesTheSameFifteenMinuteScreenLimit() {
        player(durationMs = 3 * 60 * 60_000L)
        footer.performTouchInput { swipeUp() }
        row.performTouchInput { click(Offset(width * .75f, centerY)) }
        compose.runOnIdle {
            val advance =
                actions.filterIsInstance<PlayerAction.OnSeek>().single().positionMs - 10_000L
            // A quarter of the row is 3m45s, allowing for whole-pixel rounding.
            assertTrue("Advanced by $advance ms", advance in 224_000L..226_000L)
        }
    }

    @Test
    fun draggingRightSeeksEarlierAndPlayDoesNotSeekTwice() {
        player()
        footer.performTouchInput { swipeUp() }
        row.performTouchInput { swipeRight() }
        compose.onNodeWithContentDescription(context.getString(R.string.play)).performClick()
        row.assertDoesNotExist()
        compose.runOnIdle {
            assertTrue(actions.filterIsInstance<PlayerAction.OnSeek>().single().positionMs < 10000)
            assertEquals(PlayerAction.Play, actions.last())
        }
    }
}
