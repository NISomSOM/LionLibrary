package com.singam.lionlibrary.ui

import android.app.Application
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.singam.lionlibrary.domain.model.LibraryQuery
import com.singam.lionlibrary.domain.model.MediaFilter
import com.singam.lionlibrary.presentation.common.UiText
import com.singam.lionlibrary.presentation.library.LibraryScreen
import com.singam.lionlibrary.presentation.library.LibraryState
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
class LibrarySearchRobolectricTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun downloaderIsOfferedOnlyForACompletedLibrarySearchWithoutMatches() {
        val query = LibraryQuery(text = "North & South")
        val empty = LibraryState(query = query, isLoading = false)
        val state = mutableStateOf(empty)
        val searches = mutableListOf<LibraryQuery>()
        compose.setContent {
            LionLibraryTheme {
                LibraryScreen(
                    state.value,
                    {},
                    { _, _ -> },
                    {},
                    onSearchDownloader = { searches.add(it) },
                )
            }
        }
        val button = compose.onNodeWithText("Search in LionDownloader")
        compose.onNodeWithText("No matches for “North & South”").assertExists()
        compose.onNodeWithText("Reset filters").assertExists()
        button.performClick()
        compose.runOnIdle { assertEquals(listOf(query), searches) }
        for (other in
            listOf(
                empty.copy(query = LibraryQuery(text = "  ", type = MediaFilter.MOVIES)),
                empty.copy(query = query.copy(watchlistOnly = true)),
                empty.copy(error = UiText.Dynamic("Unavailable")),
                empty.copy(items = listOf(media(1L, title = query.text))),
                empty.copy(isLoading = true),
            )) {
            compose.runOnIdle { state.value = other }
            button.assertDoesNotExist()
        }
    }
}
