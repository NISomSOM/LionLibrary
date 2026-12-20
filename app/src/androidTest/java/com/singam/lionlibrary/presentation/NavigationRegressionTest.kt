package com.singam.lionlibrary.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.*
import androidx.navigation.toRoute
import com.singam.lionlibrary.presentation.library.LibraryRoot
import com.singam.lionlibrary.presentation.navigation.*
import com.singam.lionlibrary.ui.theme.LionLibraryTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/**
 * Break vector: a parameterized Library entry saved under Home must not hijack Home restoration.
 */
class NavigationRegressionTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun homeReselectionAndDownloaderActionPreserveHomeEntry() {
        lateinit var controller: androidx.navigation.NavHostController
        var navigationChanges = 0
        var downloaderOpens = 0
        compose.setContent {
            LionLibraryTheme {
                controller = rememberNavController()
                Box(Modifier.fillMaxSize()) {
                    NavHost(controller, startDestination = HomeRoute) {
                        composable<HomeRoute> {
                            var position by remember { mutableIntStateOf(0) }
                            Text("Position: $position", Modifier.clickable { position++ })
                        }
                    }
                    BottomNavBar(
                        controller,
                        onOpenDownloader = { downloaderOpens++ },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }
        compose.onNodeWithText("Position: 0").performClick()
        lateinit var original: androidx.navigation.NavBackStackEntry
        compose.runOnIdle {
            original = controller.currentBackStackEntry!!
            controller.addOnDestinationChangedListener { _, _, _ -> navigationChanges++ }
        }
        val initialChanges = navigationChanges
        repeat(3) { compose.onNodeWithText("Home").performClick() }
        compose.onNodeWithText("Downloader").performClick()
        compose.onNodeWithText("Position: 1").assertIsDisplayed()
        compose.runOnIdle {
            assertSame(original, controller.currentBackStackEntry)
            assertEquals(initialChanges, navigationChanges)
            assertEquals(1, downloaderOpens)
        }
    }

    @Test
    fun watchlistAndLibraryHaveSeparateSearchAndSelection() {
        compose.setContent {
            LionLibraryTheme {
                val controller = rememberNavController()
                val snackbar = remember { SnackbarHostState() }
                Box(Modifier.fillMaxSize()) {
                    NavHost(controller, startDestination = HomeRoute) {
                        composable<HomeRoute> { Text("Start") }
                        composable<LibraryRoute> {
                            LibraryRoot(snackbar, onMediaClick = { _, _ -> }, onSettingsClick = {})
                        }
                        composable<WatchlistRoute> {
                            LibraryRoot(
                                snackbar,
                                onMediaClick = { _, _ -> },
                                onSettingsClick = {},
                                watchlistOnly = true,
                            )
                        }
                    }
                    BottomNavBar(controller, {}, Modifier.align(Alignment.BottomCenter))
                }
            }
        }
        val library = compose.onNode(hasText("Library") and hasClickAction())
        val saved = compose.onNode(hasText("Watchlist") and hasClickAction())
        library.performClick()
        library.assertIsSelected()
        compose.onAllNodesWithText("Watchlist").assertCountEquals(1)
        compose.onNode(hasSetTextAction()).performTextReplacement("Library search")
        saved.performClick()
        saved.assertIsSelected()
        library.assertIsNotSelected()
        compose.onNode(hasText("Watchlist") and hasClickAction().not()).assertExists()
        compose.onNodeWithText("Library search").assertDoesNotExist()
        compose.onNode(hasSetTextAction()).performTextReplacement("Saved search")
        library.performClick()
        compose.onNode(hasSetTextAction()).assertTextContains("Library search")
        saved.performClick()
        compose.onNode(hasSetTextAction()).assertTextContains("Saved search")
    }

    @Test
    fun filteredLibraryCanAlwaysReturnToHomeAcrossSavedTabStacks() {
        lateinit var controller: androidx.navigation.NavHostController
        compose.setContent {
            LionLibraryTheme {
                controller = rememberNavController()
                Box(Modifier.fillMaxSize()) {
                    NavHost(controller, startDestination = HomeRoute) {
                        composable<HomeRoute> {
                            Text(
                                "Open Movies",
                                Modifier.clickable {
                                    controller.navigate(LibraryRoute("MOVIES")) {
                                        popUpTo<HomeRoute> { saveState = true }
                                        launchSingleTop = true
                                    }
                                },
                            )
                        }
                        composable<LibraryRoute> { entry ->
                            Text("Library filter: ${entry.toRoute<LibraryRoute>().filter}")
                        }
                        composable<SettingsRoute> { Text("Settings page") }
                    }
                    BottomNavBar(
                        controller,
                        onOpenDownloader = {},
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }
        repeat(2) {
            compose.onNodeWithText("Open Movies").performClick()
            compose.onNodeWithText("Library filter: MOVIES").assertExists()
            compose.onNodeWithText("Settings").performClick()
            compose.onNodeWithText("Library").performClick()
            compose.onNodeWithText("Home").performClick()
            compose.onNodeWithText("Open Movies").assertIsDisplayed()
            compose.runOnIdle { assertTrue(controller.currentDestination!!.hasRoute<HomeRoute>()) }
        }
    }
}
