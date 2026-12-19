package com.singam.lionlibrary.ui

import android.app.Application
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.singam.lionlibrary.presentation.player.DelayControl
import com.singam.lionlibrary.presentation.player.scrubPosition
import com.singam.lionlibrary.ui.theme.LionLibraryTheme
import org.junit.Assert.assertEquals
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
                it(1.237f)
            }
        compose.onNodeWithText("+1.24 s").assertExists()
        compose.onNodeWithText("Reset").performClick()
        compose.onNodeWithText("0.00 s").assertExists()
        assertEquals(1240L, scrubPosition(.1237f, 10000))
        assertEquals(10003L, scrubPosition(1f, 10003))
    }
}
