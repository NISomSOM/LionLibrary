package com.singam.lionlibrary.ui

import android.app.Application
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.singam.lionlibrary.domain.model.CastMember
import com.singam.lionlibrary.domain.model.MediaType
import com.singam.lionlibrary.domain.model.TitleCredits
import com.singam.lionlibrary.domain.model.TitleCreditsKey
import com.singam.lionlibrary.domain.repository.TitleRatingSite
import com.singam.lionlibrary.presentation.components.GenreLinks
import com.singam.lionlibrary.presentation.components.LeadCreditLine
import com.singam.lionlibrary.presentation.components.PreviewFilm
import com.singam.lionlibrary.presentation.details.CastCreditsRow
import com.singam.lionlibrary.presentation.details.DetailsScreen
import com.singam.lionlibrary.presentation.details.DetailsState
import com.singam.lionlibrary.presentation.home.HomeScreen
import com.singam.lionlibrary.presentation.home.HomeState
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
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3WindowSizeClassApi::class)
class MetadataLinksRobolectricTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun castRowKeepsItsHeightWhenLongCreditsScrollIntoView() {
        val longName = "An actor with a long name that wraps"
        val cast =
            List(10) { CastMember("Actor ${it + 1}", null) } +
                CastMember(longName, "A long character name that also wraps")
        compose.setContent {
            LionLibraryTheme {
                Column(Modifier.width(260.dp)) {
                    CastCreditsRow(cast, expanded = true, onToggle = {})
                    Text("Below cast")
                }
            }
        }
        val below = compose.onNodeWithText("Below cast")
        val before = below.fetchSemanticsNode().boundsInRoot.top
        compose.onNode(hasScrollAction()).performScrollToIndex(cast.lastIndex)
        compose.onNodeWithText(longName).assertExists()
        assertEquals(before, below.fetchSemanticsNode().boundsInRoot.top, 0.5f)
    }

    @Test
    fun directorCastAndGenreTapsDispatchTheSelectedLabel() {
        val people = mutableListOf<String>()
        val genres = mutableListOf<String>()
        compose.setContent {
            LionLibraryTheme {
                Column {
                    LeadCreditLine(
                        names = listOf("First Director", "Second Director"),
                        isMovie = true,
                        onPersonClick = { people += it },
                    )
                    GenreLinks(listOf("Drama", "Comedy"), onGenreClick = { genres += it })
                    CastCreditsRow(
                        listOf(CastMember("An Actor", "A Character")),
                        expanded = true,
                        onToggle = {},
                        onPersonClick = { people += it },
                    )
                }
            }
        }

        tapWithinText("Directed by First Director, Second Director", "Second Director")
        tapWithinText("Drama • Comedy", "Comedy")
        compose.onNodeWithText("An Actor").performTouchInput { click() }
        compose.runOnIdle {
            assertEquals(listOf("Second Director", "An Actor"), people)
            assertEquals(listOf("Comedy"), genres)
        }
    }

    @Test
    @Config(qualifiers = "w412dp-h1000dp-port")
    fun detailsCastStartsHiddenAndCanBeShownAndHiddenAgain() {
        showDetailsWithCast(DpSize(412.dp, 1000.dp))
        compose.onNodeWithTag("details-list").performScrollToIndex(1)
        assertCastDisclosure()
    }

    @Test
    @Config(qualifiers = "sw600dp-w1000dp-h700dp-land")
    fun twoPaneDetailsAlsoLetsUsersShowAndHideCast() {
        showDetailsWithCast(DpSize(1000.dp, 700.dp))
        assertCastDisclosure()
    }

    private fun showDetailsWithCast(size: DpSize) {
        compose.setContent {
            LionLibraryTheme {
                DetailsScreen(
                    state =
                        DetailsState(
                            media = PreviewFilm.copy(mediaType = MediaType.TV_SHOW),
                            credits = TitleCredits(emptyList(), listOf(CastMember("An Actor"))),
                            isLoading = false,
                        ),
                    windowSizeClass = WindowSizeClass.calculateFromSize(size),
                    onAction = {},
                )
            }
        }
    }

    private fun assertCastDisclosure() {
        compose.onNodeWithText("Cast").assertExists()
        compose.onNodeWithText("An Actor").assertDoesNotExist()
        compose.onNodeWithContentDescription("Show cast").performScrollTo().performClick()
        compose.onNodeWithText("An Actor").assertExists()
        compose.onNodeWithContentDescription("Hide cast").performClick()
        compose.onNodeWithText("An Actor").assertDoesNotExist()
        compose.onNodeWithContentDescription("Show cast").assertExists()
    }

    @Test
    @Config(qualifiers = "w412dp-h1000dp-port")
    fun featuredMovieOmitsCreditsAndKeepsGenreAndRatingLinks() {
        val genres = mutableListOf<String>()
        val ratings = mutableListOf<Pair<Long, TitleRatingSite>>()
        val first =
            PreviewFilm.copy(
                id = 1,
                tmdbId = 101,
                genres = "Drama",
                duration = null,
                year = 2000,
                isUnidentified = false,
                rating = 7.5f,
                letterboxdRating = 4f,
            )
        val next =
            first.copy(
                id = 2,
                tmdbId = 102,
                genres = "Crime",
            )
        compose.setContent {
            LionLibraryTheme {
                HomeScreen(
                    state =
                        HomeState(
                            carouselItems = listOf(first, next),
                            isLoading = false,
                            featuredCredits =
                                mapOf(
                                    TitleCreditsKey(101, true) to listOf("The Director"),
                                    TitleCreditsKey(102, true) to listOf("Another Director"),
                                ),
                        ),
                    windowSizeClass = WindowSizeClass.calculateFromSize(DpSize(360.dp, 800.dp)),
                    onAction = {},
                    onGenreClick = { genres += it },
                    onRatingClick = { media, site -> ratings += media.id to site },
                )
            }
        }
        activateOnlyLink("Movie  •  Drama  •  2000", "Drama")
        compose.onNodeWithText("Directed by The Director").assertDoesNotExist()
        compose
            .onNodeWithContentDescription("Rating 7.5 out of 10")
            .performSemanticsAction(SemanticsActions.OnClick)
        compose
            .onNodeWithContentDescription("Letterboxd rating 4.0 out of 5")
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.runOnIdle {
            assertEquals(listOf("Drama"), genres)
            assertEquals(
                listOf(1L to TitleRatingSite.IMDB, 1L to TitleRatingSite.LETTERBOXD),
                ratings,
            )
        }
    }

    @Test
    @Config(qualifiers = "w412dp-h1000dp-port")
    fun movieDetailsCreditFollowsRuntimeAndRatingLinks() {
        val ratings = mutableListOf<Pair<Long, TitleRatingSite>>()
        val people = mutableListOf<String>()
        val movie =
            PreviewFilm.copy(
                id = 7,
                tmdbId = 77,
                year = 2000,
                duration = 120,
                rating = 8f,
                letterboxdRating = 4f,
            )
        compose.setContent {
            LionLibraryTheme {
                DetailsScreen(
                    state =
                        DetailsState(
                            media = movie,
                            credits = TitleCredits(listOf("The Director"), emptyList()),
                            isLoading = false,
                        ),
                    windowSizeClass = WindowSizeClass.calculateFromSize(DpSize(360.dp, 800.dp)),
                    onAction = {},
                    onPersonClick = { people += it },
                    onRatingClick = { media, site -> ratings += media.id to site },
                )
            }
        }
        assertCreditBelowMetadata("Directed by The Director")
        activateOnlyLink("Directed by The Director", "The Director")
        compose
            .onNodeWithContentDescription("Rating 8.0 out of 10")
            .performSemanticsAction(SemanticsActions.OnClick)
        compose
            .onNodeWithContentDescription("Letterboxd")
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.runOnIdle {
            assertEquals(listOf("The Director"), people)
            assertEquals(
                listOf(7L to TitleRatingSite.IMDB, 7L to TitleRatingSite.LETTERBOXD),
                ratings,
            )
        }
    }

    @Test
    @Config(qualifiers = "w412dp-h1000dp-port")
    fun showDetailsCreditFollowsRuntimeAndRating() {
        val show =
            PreviewFilm.copy(
                id = 8,
                tmdbId = 88,
                mediaType = MediaType.TV_SHOW,
                year = 2000,
                duration = 120,
                rating = 8f,
            )
        compose.setContent {
            LionLibraryTheme {
                DetailsScreen(
                    state =
                        DetailsState(
                            media = show,
                            credits = TitleCredits(listOf("The Creator"), emptyList()),
                            isLoading = false,
                        ),
                    windowSizeClass = WindowSizeClass.calculateFromSize(DpSize(360.dp, 800.dp)),
                    onAction = {},
                )
            }
        }
        assertCreditBelowMetadata("Created by The Creator")
    }

    private fun assertCreditBelowMetadata(creditText: String) {
        val runtime = compose.onNodeWithText("2000 • 2h 0m").fetchSemanticsNode().boundsInRoot
        val rating =
            compose
                .onNodeWithContentDescription("Rating 8.0 out of 10")
                .fetchSemanticsNode()
                .boundsInRoot
        val credit = compose.onNodeWithText(creditText).fetchSemanticsNode().boundsInRoot
        assertTrue(credit.height > 0 && credit.top >= maxOf(runtime.bottom, rating.bottom))
    }

    private fun tapWithinText(fullText: String, segment: String) {
        val node = compose.onNodeWithText(fullText)
        val layout = textLayout(fullText, segment)
        val position = layout.getBoundingBox(fullText.indexOf(segment) + segment.length / 2).center
        node.performTouchInput { click(position) }
    }

    private fun activateOnlyLink(fullText: String, segment: String) {
        textLayout(fullText, segment)
        compose
            .onNode(hasAnyAncestor(hasText(fullText)) and hasClickAction(), useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun textLayout(fullText: String, segment: String): TextLayoutResult {
        val node = compose.onNodeWithText(fullText)
        val results = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        val offset = fullText.indexOf(segment) + segment.length / 2
        val layout = results.single()
        val link = layout.layoutInput.text.getLinkAnnotations(offset, offset + 1).single().item
        assertEquals(TextDecoration.None, link.styles?.style?.textDecoration)
        return layout
    }
}
