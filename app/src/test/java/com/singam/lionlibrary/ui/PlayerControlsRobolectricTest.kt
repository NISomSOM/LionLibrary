package com.singam.lionlibrary.ui

import android.app.Application
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.singam.lionlibrary.domain.model.PlayerGesturePreferences
import com.singam.lionlibrary.presentation.common.UiText
import com.singam.lionlibrary.presentation.player.PlayerAction
import com.singam.lionlibrary.presentation.player.PlayerScreen
import com.singam.lionlibrary.presentation.player.PlayerState
import com.singam.lionlibrary.ui.theme.LionLibraryTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class PlayerControlsRobolectricTest {
    @get:Rule val compose = createComposeRule()
    private val actions = mutableListOf<PlayerAction>()

    private fun player(
        state: PlayerState,
        gestures: PlayerGesturePreferences = PlayerGesturePreferences(),
    ) {
        compose.setContent {
            LionLibraryTheme {
                PlayerScreen(
                    state = state,
                    positionMs = { 45_000L },
                    videoSurface = {},
                    onAction = { actions.add(it) },
                    onBack = {},
                    gestures = gestures,
                )
            }
        }
    }

    @Test
    fun missingTargetOffersRetryWithoutEitherExternalLaunchButton() {
        player(PlayerState(failure = UiText.Dynamic("Missing")))
        compose.onNodeWithContentDescription("Open External").assertDoesNotExist()
        compose.onNodeWithText("Open externally").assertDoesNotExist()
        compose.onNodeWithText("Retry").performClick()
        compose.runOnIdle { assertEquals(PlayerAction.Retry, actions.single()) }
    }

    @Test
    fun forwardNinetySecondsIsRelativeEvenBeforeDurationArrives() {
        player(PlayerState(videoPath = "content://fixture/video", durationMs = 0))
        compose.onNodeWithText("+90s").performClick()
        compose.runOnIdle { assertEquals(PlayerAction.OnSeekBy(90_000L), actions.single()) }
    }

    @Test
    fun doubleTapMustStayWithinOneEnabledThirdOfThePicture() {
        player(
            PlayerState(showControls = false),
            PlayerGesturePreferences(doubleTapSeekForward = false),
        )
        val video = compose.onNodeWithTag("player-gestures")
        video.performTouchInput {
            click(center.copy(x = width * .2f))
            advanceEventTime(60)
            click(center.copy(x = width * .8f))
        }
        compose.runOnIdle {
            assertEquals(
                listOf(
                    PlayerAction.OnPictureTapped,
                    PlayerAction.OnControlsVisibilityChanged(true),
                ),
                actions,
            )
            actions.clear()
        }
        video.performTouchInput { doubleClick(center.copy(x = width * .2f)) }
        compose.runOnIdle {
            assertEquals(
                listOf(PlayerAction.OnPictureTapped, PlayerAction.OnSeekBy(-10_000L)),
                actions,
            )
        }
    }
}
