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

    private val row
        get() = compose.onNodeWithTag("filmstrip")

    private fun player(path: String? = null, playing: Boolean = false) {
        compose.setContent {
            back = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
            LionLibraryTheme {
                PlayerScreen(
                    state = PlayerState(durationMs = 30000, isPlaying = playing, videoPath = path),
                    positionMs = { 10000L },
                    videoSurface = {},
                    onAction = { actions.add(it) },
                    onBack = {},
                )
            }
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
            bar.performTouchInput { swipeUp() }
            row.assertIsDisplayed()
        } finally {
            file.delete()
        }
    }

    @Test
    fun pullUpAnchorsAtPlaybackThenCancelRestoresPositionAndPlayState() {
        player(playing = true)
        bar.performTouchInput { swipe(center, center - Offset(0f, height * 2f)) }
        row.assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(
                listOf(PlayerAction.Pause),
                actions.filterNot { it is PlayerAction.OnTimelineDrag },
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
    fun pullAfterHorizontalScrubKeepsTargetAndBackRestoresPausedPlayer() {
        player()
        bar.performTouchInput {
            down(center)
            moveTo(Offset(width * .75f, centerY))
            moveTo(Offset(width * .75f, -height.toFloat()))
            up()
        }
        row.assertIsDisplayed()
        compose.runOnIdle { back.onBackPressed() }
        row.assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(
                listOf(PlayerAction.OnSeek(22500), PlayerAction.OnSeek(10000)),
                actions.filterIsInstance<PlayerAction.OnSeek>(),
            )
            assertFalse(actions.contains(PlayerAction.Play))
        }
    }

    @Test
    fun draggingRightSeeksEarlierAndPlayDoesNotSeekTwice() {
        player()
        bar.performTouchInput { swipeUp() }
        row.performTouchInput { swipeRight() }
        compose.onNodeWithContentDescription(context.getString(R.string.play)).performClick()
        row.assertDoesNotExist()
        compose.runOnIdle {
            assertTrue(actions.filterIsInstance<PlayerAction.OnSeek>().single().positionMs < 10000)
            assertEquals(PlayerAction.Play, actions.last())
        }
    }
}
