package com.singam.lionlibrary.ui

import android.app.Application
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.singam.lionlibrary.domain.model.LibrarySort
import com.singam.lionlibrary.presentation.library.*
import com.singam.lionlibrary.testing.media
import com.singam.lionlibrary.ui.theme.LionLibraryTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "w600dp-h900dp")
class LibraryEpisodesRobolectricTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun cardOpensPickerAndActionsUseTheSelectedFile() {
        val files =
            listOf(10L, 2L).map {
                media(
                    it,
                    title = "Samurai Champloo S1E$it",
                    tmdbId = null,
                    isUnidentified = true,
                    filePath =
                        "content://com.android.externalstorage.documents/tree/shows/document/shows%2FSamurai%20Champloo%20-%20S1E$it%20-%20Title%20$it.mkv",
                )
            }
        val listing = libraryListing(files, LibrarySort.TITLE_ASC)
        val opened = mutableListOf<Long>()
        val actions = mutableListOf<LibraryAction>()
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            LionLibraryTheme {
                LibraryScreen(
                    LibraryState(
                        items = listing.cards,
                        localEpisodes = listing.episodes,
                        isLoading = false,
                    ),
                    { actions.add(it) },
                    { id, _ -> opened.add(id) },
                    {},
                )
            }
        }
        compose.onNodeWithText("Samurai Champloo S1E10").assertDoesNotExist()
        compose.onNodeWithText("2 local files").assertExists()
        compose.onNodeWithText("Samurai Champloo").performClick()
        compose.onNodeWithText("Title 10").assertExists()
        compose.onNodeWithText("S1 E10").performClick()
        compose.runOnIdle { assertEquals(listOf(10L), opened) }
        compose.onNodeWithText("S1 E10").assertDoesNotExist()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("S1 E10").assertDoesNotExist()
        compose.onNodeWithText("Samurai Champloo").performClick()
        compose.onAllNodesWithContentDescription("Media options")[1].performClick()
        compose.runOnIdle {
            assertEquals(10L, (actions.single() as LibraryAction.MediaOptions).item?.id)
        }
    }
}
