package com.singam.lionlibrary.ui

import android.app.Application
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import com.singam.lionlibrary.domain.repository.ArtworkRepository
import com.singam.lionlibrary.presentation.components.LocalArtworkStore
import com.singam.lionlibrary.presentation.components.LocalLongPressOrigin
import com.singam.lionlibrary.presentation.components.LongPressOrigin
import com.singam.lionlibrary.presentation.components.MediaRow
import com.singam.lionlibrary.presentation.components.PreviewFilm
import com.singam.lionlibrary.presentation.components.artworkKey
import com.singam.lionlibrary.presentation.navigation.BottomNavBarContent
import com.singam.lionlibrary.ui.theme.LionLibraryTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ScrollingRobolectricTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun navigationInsetDoesNotChangeDuringCollapseOrExpansion() {
        val compact = mutableStateOf(false)
        val heights = mutableSetOf<Int>()
        compose.setContent {
            LionLibraryTheme {
                BottomNavBarContent(
                    0,
                    {},
                    Modifier.onSizeChanged { heights.add(it.height) },
                    compact.value,
                )
            }
        }
        compose.runOnIdle { compact.value = true }
        compose.onNodeWithText("Library").assertDoesNotExist()
        compose.runOnIdle { compact.value = false }
        compose.onNodeWithText("Library").assertExists()
        assertEquals(1, heights.size)
    }

    @Test
    fun swipingPastPostersDoesNotOpenThemAndReusedCardsStillAcceptTapsAndLongPresses() {
        val films = List(25) { PreviewFilm.copy(id = it.toLong(), title = "Film $it") }
        val opened = mutableListOf<Long>()
        val held = mutableListOf<Long>()
        val origin = LongPressOrigin()
        compose.setContent {
            LionLibraryTheme {
                CompositionLocalProvider(LocalLongPressOrigin provides origin) {
                    MediaRow(
                        "Films",
                        films,
                        { opened.add(it.id) },
                        Modifier.width(280.dp),
                        onItemLongClick = { held.add(it.id) },
                        shelfKey = "films",
                    )
                }
            }
        }
        val shelf = compose.onNode(hasScrollAction())
        shelf.performTouchInput { swipeLeft(durationMillis = 100) }
        shelf.performScrollToIndex(24)
        compose.onNodeWithText("Film 24").performTouchInput { longClick() }
        compose.runOnIdle { assertNotNull(origin.consume()) }
        shelf.performScrollToIndex(0)
        compose.onNodeWithText("Film 0").performTouchInput { click() }
        compose.waitForIdle()
        assertEquals(listOf(0L), opened)
        assertEquals(listOf(24L), held)
    }

    @Test
    fun publishingOnePosterOnlyChangesItsOwnMemoryKey() {
        val versions = mutableMapOf<String, Long>()
        val store =
            object : ArtworkRepository {
                override val revision = MutableStateFlow(0L)

                override fun versionOf(path: String) = versions[path] ?: 0L
            }
        val revision = mutableStateOf(0L)
        var keys = emptyList<String>()
        compose.setContent {
            LionLibraryTheme(artworkRevision = revision.value) {
                CompositionLocalProvider(LocalArtworkStore provides store) {
                    keys = listOf(artworkKey("a"), artworkKey("b"))
                }
            }
        }
        val before = compose.runOnIdle { keys }
        compose.runOnIdle {
            versions["a"] = 1L
            revision.value = 1L
        }
        compose.runOnIdle {
            assertNotEquals(before[0], keys[0])
            assertEquals(before[1], keys[1])
        }
    }
}
