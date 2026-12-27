package com.singam.lionlibrary.ui

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.singam.lionlibrary.presentation.components.LocalLongPressOrigin
import com.singam.lionlibrary.presentation.components.LongPressOrigin
import com.singam.lionlibrary.presentation.components.MediaRow
import com.singam.lionlibrary.presentation.components.PreviewFilm
import com.singam.lionlibrary.presentation.navigation.LocalPosterTapOrigin
import com.singam.lionlibrary.presentation.navigation.PosterSharedElementKey
import com.singam.lionlibrary.presentation.navigation.PosterTapOrigin
import com.singam.lionlibrary.presentation.navigation.detailsPosterSharedBounds
import com.singam.lionlibrary.presentation.navigation.posterCardSharedBounds
import com.singam.lionlibrary.presentation.navigation.posterHeroHeight
import com.singam.lionlibrary.ui.theme.LionLibraryTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class PosterOriginRobolectricTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun posterHeightRespondsToWindowResizingWithoutAConfigurationChange() {
        val width = mutableStateOf(360.dp)
        val window =
            object : WindowInfo {
                override val isWindowFocused = true
                override val containerDpSize
                    get() = DpSize(width.value, 900.dp)
            }
        var height = 0.dp
        compose.setContent {
            CompositionLocalProvider(LocalWindowInfo provides window) {
                height = posterHeroHeight()
            }
        }
        compose.runOnIdle {
            assertEquals(540.dp, height)
            width.value = 200.dp
        }
        compose.runOnIdle {
            assertEquals(420.dp, height)
            width.value = 800.dp
        }
        compose.runOnIdle { assertEquals(760.dp, height) }
    }

    @Test
    fun postersKeepTheirLayoutAndSemanticsOutsideTheTransitionHost() {
        val key = PosterSharedElementKey(42L, "films")
        compose.setContent {
            Box(
                Modifier.testTag("card")
                    .width(92.dp)
                    .posterCardSharedBounds(key.mediaId, key.origin)
            )
            Box(Modifier.testTag("hero").width(210.dp).detailsPosterSharedBounds(key))
        }
        compose.onNodeWithTag("card").assertWidthIsEqualTo(92.dp)
        compose.onNodeWithTag("hero").assertWidthIsEqualTo(210.dp)
    }

    @Test
    fun relatedShelfExposesOnlyTheRealTapAction() {
        val origin = LongPressOrigin()
        var opened: Long? = null
        compose.setContent {
            LionLibraryTheme {
                CompositionLocalProvider(LocalLongPressOrigin provides origin) {
                    MediaRow("Related", listOf(PreviewFilm), { opened = it.id })
                }
            }
        }
        compose
            .onNodeWithText(PreviewFilm.title)
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnLongClick))
            .performClick()
        compose.runOnIdle {
            assertEquals(PreviewFilm.id, opened)
            assertNull(origin.consume())
        }
    }

    @Test
    fun onlyAcceptedTapsRetainGeometryUntilReturn() {
        val origin = PosterTapOrigin()
        val film = PreviewFilm.copy(posterPath = "poster")
        val key = PosterSharedElementKey(film.id, "films")
        compose.setContent {
            LionLibraryTheme {
                CompositionLocalProvider(LocalPosterTapOrigin provides origin) {
                    MediaRow("Films", listOf(film), {}, shelfKey = "films")
                }
            }
        }
        compose.runOnIdle { assertNull(origin.cardBoundsOf(key)) }
        compose.onNodeWithText(film.title).performClick()
        compose.runOnIdle {
            assertEquals("films" to "poster", origin.consume(accepted = true))
            val original = requireNotNull(origin.cardBoundsOf(key))
            assertTrue(original.width > 0)
            origin.setShrinksOnClose(key, true)
            val other = key.copy(origin = "other")
            origin.onCardTapped(other, "ignored", Rect.Zero)
            assertNull(origin.consume(accepted = false))
            repeat(1000) { origin.onCardPlaced(other.copy(mediaId = it.toLong()), Rect.Zero) }
            assertNull(origin.cardBoundsOf(other))
            assertEquals(original, origin.cardBoundsOf(key))
            val moved = original.copy(top = original.top + 1)
            origin.onCardPlaced(key, moved)
            assertEquals(moved, origin.cardBoundsOf(key))
            assertTrue(origin.shrinksOnClose(key))
            origin.returnedToShelf()
            assertNull(origin.cardBoundsOf(key))
            assertFalse(origin.shrinksOnClose(key))
        }
    }
}
