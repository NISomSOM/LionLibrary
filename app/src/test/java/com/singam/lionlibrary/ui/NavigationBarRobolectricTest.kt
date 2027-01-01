package com.singam.lionlibrary.ui

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import com.singam.lionlibrary.presentation.navigation.BottomNavBarContent
import com.singam.lionlibrary.presentation.settings.SettingsAction
import com.singam.lionlibrary.presentation.settings.SettingsScreen
import com.singam.lionlibrary.presentation.settings.SettingsState
import com.singam.lionlibrary.ui.theme.LionLibraryTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Break vectors: labels lost to accessibility when compact, and compacting at large text. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class NavigationBarRobolectricTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun hidingShortcutsShrinksAndRecentersTheBar() {
        val hidden = mutableStateOf(emptySet<String>())
        compose.setContent {
            LionLibraryTheme { BottomNavBarContent(2, {}, hiddenItems = hidden.value) }
        }
        fun bounds(label: String) = compose.onNodeWithText(label).fetchSemanticsNode().boundsInRoot
        val fullLeft = bounds("Home").left
        val fullRight = bounds("Settings").right
        compose.runOnIdle { hidden.value = setOf("watchlist", "downloader") }
        val left = bounds("Home").left
        val right = bounds("Settings").right
        assertEquals((fullRight - fullLeft) * 0.8f, right - left, 1f)
        assertTrue(left > fullLeft)
        assertTrue(right < fullRight)
        assertEquals((fullLeft + fullRight) / 2f, bounds("Library").center.x, 1f)
        compose.runOnIdle { hidden.value = setOf("watchlist", "downloader", "home", "library") }
        assertTrue(bounds("Settings").width < right - left)
        assertEquals((fullLeft + fullRight) / 2f, bounds("Settings").center.x, 1f)
        compose.runOnIdle { hidden.value = emptySet() }
        assertEquals(fullLeft, bounds("Home").left, 1f)
    }

    @Test
    fun compactBarAlsoShrinksWithThreeShortcuts() {
        val hidden = mutableStateOf(emptySet<String>())
        compose.setContent {
            LionLibraryTheme {
                BottomNavBarContent(2, {}, compact = true, hiddenItems = hidden.value)
            }
        }
        fun bounds(label: String) =
            compose.onNodeWithContentDescription(label).fetchSemanticsNode().boundsInRoot
        fun width() = bounds("Settings").right - bounds("Home").left
        val fullWidth = width()
        compose.runOnIdle { hidden.value = setOf("watchlist", "downloader") }
        assertEquals(fullWidth * 0.8f, width(), 1f)
    }

    @Test
    fun dialogRendersSavedVisibilityAndKeepsSettingsAvailable() {
        var action: SettingsAction? = null
        compose.setContent {
            LionLibraryTheme {
                SettingsScreen(
                    SettingsState(navDraft = setOf("watchlist")),
                    { action = it },
                    {},
                    {},
                )
            }
        }
        compose.onNodeWithText("Watchlist").assertIsOff().performClick()
        assertEquals(SettingsAction.ToggleNavigation("watchlist"), action)
        compose.onNode(hasText("Settings") and isToggleable()).assertIsOn().assertIsNotEnabled()
        compose.onNodeWithText("Save").performClick()
        assertEquals(SettingsAction.SaveNavigation, action)
    }

    @Test
    fun hiddenDestinationsDoNotShiftTargets() {
        var clicked = -1
        compose.setContent {
            LionLibraryTheme {
                BottomNavBarContent(
                    2,
                    { clicked = it },
                    hiddenItems = setOf("home", "watchlist", "downloader", "settings"),
                )
            }
        }
        compose.onNodeWithText("Watchlist").assertDoesNotExist()
        compose.onNodeWithText("Downloader").assertDoesNotExist()
        compose.onNodeWithText("Library").assertIsSelected().performClick()
        assertEquals(2, clicked)
        compose.onNodeWithText("Settings").performClick()
        assertEquals(4, clicked)
    }

    @Test
    fun watchlistIsSecondAndLibraryIsCentered() {
        compose.setContent { LionLibraryTheme { BottomNavBarContent(2, {}) } }

        fun bounds(label: String) = compose.onNodeWithText(label).fetchSemanticsNode().boundsInRoot
        val home = bounds("Home")
        val library = bounds("Library")
        val settings = bounds("Settings")
        assertEquals(home.right, bounds("Watchlist").left, 1f)
        assertEquals((home.left + settings.right) / 2f, library.center.x, 1f)
        compose.onNodeWithText("Library").assertIsSelected()
    }

    @Test
    fun compactBarHidesLabelsButKeepsTheirNames() {
        compose.setContent { LionLibraryTheme { BottomNavBarContent(0, {}, compact = true) } }

        compose.onNodeWithText("Library").assertDoesNotExist()
        compose.onNodeWithContentDescription("Library").assertExists()
        compose.onNodeWithContentDescription("Watchlist").assertExists()
        compose.onNodeWithContentDescription("Downloader").assertExists()
    }

    @Test
    fun largeTextKeepsLabelsEvenWhenCompactIsRequested() {
        compose.setContent {
            LionLibraryTheme {
                CompositionLocalProvider(LocalDensity provides Density(2.75f, fontScale = 2f)) {
                    BottomNavBarContent(2, {}, compact = true)
                }
            }
        }

        compose.onNodeWithText("Library").assertExists()
        compose.onNodeWithText("Watchlist").assertExists()
        compose.onNodeWithText("Settings").assertExists()
        compose.onNodeWithText("Downloader").assertExists()
    }
}
