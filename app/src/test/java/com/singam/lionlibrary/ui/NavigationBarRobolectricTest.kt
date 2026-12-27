package com.singam.lionlibrary.ui

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import com.singam.lionlibrary.presentation.navigation.BottomNavBarContent
import com.singam.lionlibrary.ui.theme.LionLibraryTheme
import org.junit.Assert.assertEquals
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
