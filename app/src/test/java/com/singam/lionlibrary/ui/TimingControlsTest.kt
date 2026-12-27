package com.singam.lionlibrary.ui

import android.app.Application
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.singam.lionlibrary.presentation.player.DelayControl
import com.singam.lionlibrary.presentation.player.PlayerAction
import com.singam.lionlibrary.presentation.player.PlayerScreen
import com.singam.lionlibrary.presentation.player.PlayerState
import com.singam.lionlibrary.presentation.player.engine.DialogueStep
import com.singam.lionlibrary.presentation.player.engine.SubtitleHit
import com.singam.lionlibrary.presentation.player.scrubPosition
import com.singam.lionlibrary.ui.theme.LionLibraryTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class TimingControlsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun subtitleSwipeStepsOnceAndPictureSwipeStillScrubs() {
        val actions = mutableListOf<PlayerAction>()
        var onText = true
        compose.setContent {
            LionLibraryTheme {
                PlayerScreen(
                    state =
                        PlayerState(
                            showControls = false,
                            supportsSubtitlePosition = true,
                            durationMs = 90000,
                        ),
                    positionMs = { 5000L },
                    subtitleClock = { 5140L },
                    videoSurface = {},
                    onAction = { actions.add(it) },
                    onBack = {},
                    subtitleHitTest = { _, _, result ->
                        result(if (onText) SubtitleHit(600) else null)
                    },
                )
            }
        }
        val surface = compose.onNodeWithTag("player-gestures")
        surface.performTouchInput {
            swipe(center, center.copy(x = width * .85f))
            swipe(center, center.copy(x = width * .15f))
            down(center)
            moveTo(center.copy(x = width * .8f))
            cancel()
        }
        compose.runOnIdle {
            assertEquals(
                listOf(
                    PlayerAction.OnDialogueSwipe(5140, DialogueStep.PREVIOUS),
                    PlayerAction.OnDialogueSwipe(5140, DialogueStep.NEXT),
                ),
                actions.filterIsInstance<PlayerAction.OnDialogueSwipe>(),
            )
            val offsets =
                actions.filterIsInstance<PlayerAction.OnDialogueDrag>().map { it.offsetPx }
            assertEquals(1, offsets.count { it == null })
            assertEquals(null, offsets.last())
            org.junit.Assert.assertTrue(offsets.filterNotNull().any { it > 0f })
            org.junit.Assert.assertTrue(offsets.filterNotNull().any { it < 0f })
            assertEquals(0, actions.filterIsInstance<PlayerAction.OnScrub>().size)
            actions.clear()
            onText = false
        }
        surface.performTouchInput { swipe(center, center.copy(x = width * .85f)) }
        compose.runOnIdle {
            assertEquals(1, actions.count { it == PlayerAction.OnScrubEnd })
            assertEquals(0, actions.filterIsInstance<PlayerAction.OnDialogueDrag>().size)
            assertEquals(0, actions.filterIsInstance<PlayerAction.OnDialogueSwipe>().size)
        }
    }

    @Test
    fun swipesInTheEmptySubtitleBandUseTheNearestLinesWithoutMovingSubtitles() {
        val actions = mutableListOf<PlayerAction>()
        compose.setContent {
            LionLibraryTheme {
                PlayerScreen(
                    state =
                        PlayerState(
                            showControls = false,
                            supportsSubtitlePosition = true,
                            durationMs = 90000,
                        ),
                    positionMs = { 5500L },
                    videoSurface = {},
                    onAction = { actions.add(it) },
                    onBack = {},
                    subtitleHitTest = { _, _, result -> result(SubtitleHit(inGap = true)) },
                )
            }
        }
        compose.onNodeWithTag("player-gestures").performTouchInput {
            swipe(center, center.copy(x = width * .8f))
            swipe(center, center.copy(x = width * .2f))
            swipe(center, center.copy(y = height * .25f))
        }
        compose.runOnIdle {
            assertEquals(
                listOf(
                    PlayerAction.OnDialogueSwipe(5500, DialogueStep.LAST_STARTED),
                    PlayerAction.OnDialogueSwipe(5500, DialogueStep.NEXT),
                ),
                actions.filterIsInstance<PlayerAction.OnDialogueSwipe>(),
            )
            assertEquals(0, actions.filterIsInstance<PlayerAction.OnSubtitlePositionChange>().size)
            assertEquals(0, actions.filterIsInstance<PlayerAction.OnScrub>().size)
        }
    }

    @Test
    fun captionLimitTracksFooterContentAndClearsWhenControlsLeave() {
        val state = mutableStateOf(PlayerState(title = "Movie", showControls = true))
        val compact = mutableStateOf(false)
        var limit: Float? = null
        compose.setContent {
            LionLibraryTheme {
                PlayerScreen(
                    state = state.value,
                    positionMs = { 0L },
                    videoSurface = {},
                    onAction = {},
                    onBack = {},
                    compact = compact.value,
                    onSubtitleLimit = { limit = it },
                )
            }
        }
        val initial = compose.runOnIdle { checkNotNull(limit) }
        compose.runOnIdle { state.value = state.value.copy(subtitle = "S1 E3") }
        compose.runOnIdle {
            check(checkNotNull(limit) < initial)
            state.value = state.value.copy(showControls = false)
        }
        compose.runOnIdle {
            assertEquals(null, limit)
            state.value = state.value.copy(showControls = true)
        }
        compose.runOnIdle {
            checkNotNull(limit)
            compact.value = true
        }
        compose.runOnIdle { assertEquals(null, limit) }
    }

    @Test
    fun holdRepeatsUntilReleaseOrCancellation() {
        val offset = mutableLongStateOf(0L)
        compose.setContent {
            LionLibraryTheme {
                DelayControl("Delay", offset.longValue, 60000, true, { offset.longValue += it }, {})
            }
        }
        val plus = compose.onNodeWithContentDescription("Increase")
        val minus = compose.onNodeWithContentDescription("Decrease")
        plus.performTouchInput { click() }
        compose.waitForIdle()
        assertEquals(10L, offset.longValue)
        compose.mainClock.autoAdvance = false
        plus.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(640)
        val held = offset.longValue
        org.junit.Assert.assertTrue(held >= 40L)
        plus.performTouchInput { up() }
        compose.mainClock.advanceTimeBy(500)
        assertEquals(held, offset.longValue)
        minus.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(640)
        val reduced = offset.longValue
        org.junit.Assert.assertTrue(reduced <= held - 30L)
        minus.performTouchInput { cancel(0L) }
        compose.mainClock.advanceTimeBy(500)
        assertEquals(reduced, offset.longValue)
    }

    @Test
    fun tenMillisecondButtonsSliderAndReset() {
        val offset = mutableLongStateOf(0L)
        compose.setContent {
            LionLibraryTheme {
                DelayControl(
                    "Delay",
                    offset.longValue,
                    60000,
                    true,
                    { offset.longValue += it },
                    { offset.longValue = 0 },
                )
            }
        }
        compose.onNodeWithContentDescription("Increase").performClick()
        compose.onNodeWithText("+0.01 s").assertExists()
        repeat(2) { compose.onNodeWithContentDescription("Decrease").performClick() }
        compose.onNodeWithText("-0.01 s").assertExists()
        compose
            .onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
            .performSemanticsAction(SemanticsActions.SetProgress) {
                assertTrue(it(1.237f))
            }
        compose.onNodeWithText("+1.24 s").assertExists()
        compose.onNodeWithText("Reset").performClick()
        compose.onNodeWithText("0.00 s").assertExists()
        assertEquals(1240L, scrubPosition(.1237f, 10000))
        assertEquals(10003L, scrubPosition(1f, 10003))
    }
}
