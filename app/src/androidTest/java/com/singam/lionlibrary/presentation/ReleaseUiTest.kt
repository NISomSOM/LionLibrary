package com.singam.lionlibrary.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.singam.lionlibrary.R
import com.singam.lionlibrary.domain.model.*
import com.singam.lionlibrary.domain.repository.TitleRatingSite
import com.singam.lionlibrary.presentation.common.UiText
import com.singam.lionlibrary.presentation.components.ArtworkTitle
import com.singam.lionlibrary.presentation.library.*
import com.singam.lionlibrary.presentation.player.*
import com.singam.lionlibrary.presentation.player.engine.SubtitleHit
import com.singam.lionlibrary.presentation.settings.*
import com.singam.lionlibrary.ui.theme.LionLibraryTheme
import kotlinx.coroutines.flow.MutableSharedFlow
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class ReleaseUiTest {
    @get:Rule val compose = createComposeRule()

    // Attack enlarged labels, hours-long duration and scrub/option independence after the layout
    // move.
    @Test
    fun playerFooterKeepsTimesBelowSeekbarAndAllExistingActionsReachable() {
        var position by androidx.compose.runtime.mutableLongStateOf(90_000)
        var fontScale by androidx.compose.runtime.mutableFloatStateOf(1f)
        var scrubFinished = 0
        val options = mutableListOf<String>()
        compose.setContent {
            LionLibraryTheme {
                CompositionLocalProvider(
                    LocalDensity provides Density(LocalDensity.current.density, fontScale)
                ) {
                    Box(
                        Modifier.fillMaxSize()
                            .background(androidx.compose.material3.MaterialTheme.colorScheme.scrim)
                    ) {
                        PlayerBottomControls(
                            title = "Example title",
                            subtitle = "S1 E2",
                            currentPositionMs = { position },
                            durationMs = 5_400_000,
                            isEpisode = true,
                            hasPrevious = true,
                            hasNext = true,
                            playbackSpeed = 1f,
                            aspectMode =
                                com.singam.lionlibrary.presentation.player.engine.AspectMode.FIT,
                            onScrub = { position = it },
                            onScrubEnd = { scrubFinished++ },
                            onPreviousClick = { options += "previous" },
                            onSeekForward90Click = { options += "90" },
                            onSubtitleClick = { options += "subs" },
                            onAudioClick = { options += "audio" },
                            onSpeedClick = { options += "speed" },
                            onAspectClick = { options += "aspect" },
                            onEpisodesClick = { options += "episodes" },
                            onNextClick = { options += "next" },
                            modifier =
                                Modifier.align(Alignment.BottomCenter)
                                    .safeDrawingPadding()
                                    .padding(horizontal = 24.dp, vertical = 12.dp),
                        )
                    }
                }
            }
        }
        for (scale in listOf(1f, 2f)) {
            compose.runOnIdle {
                fontScale = scale
                position = 90_000
                scrubFinished = 0
                options.clear()
            }
            val slider =
                compose.onNode(
                    SemanticsMatcher.keyIsDefined(
                        androidx.compose.ui.semantics.SemanticsActions.SetProgress
                    )
                )
            val elapsed = compose.onNodeWithText("01:30").assertIsDisplayed().fetchSemanticsNode()
            val duration =
                compose.onNodeWithText("1:30:00").assertIsDisplayed().fetchSemanticsNode()
            val sliderBounds = slider.fetchSemanticsNode().boundsInRoot
            assertTrue(elapsed.boundsInRoot.top >= sliderBounds.bottom)
            assertTrue(duration.boundsInRoot.top >= sliderBounds.bottom)
            val density = compose.density.density
            val actions =
                listOf(
                    "Previous episode" to "previous",
                    "+90s" to "90",
                    "Subtitles" to "subs",
                    "Audio Tracks" to "audio",
                    "Playback speed, 1x" to "speed",
                    "Aspect ratio, Fit" to "aspect",
                    "Episodes" to "episodes",
                    "Next episode" to "next",
                )
            for ((label, expected) in actions) {
                val option =
                    if (label == "+90s") compose.onNodeWithText(label)
                    else compose.onNodeWithContentDescription(label)
                option.performScrollTo().assertIsDisplayed()
                // Touch bounds include minimumInteractiveComponentSize; layout bounds stop at
                // the 40dp button container.
                val touchHeight = option.fetchSemanticsNode().touchBoundsInRoot.height
                assertTrue("$label touch height $touchHeight px", touchHeight >= 48 * density - 1)
                option.performClick()
                compose.runOnIdle { assertEquals(expected, options.last()) }
            }
            compose.snapshot("player-footer-${scale.toInt()}x")
            slider.performSemanticsAction(
                androidx.compose.ui.semantics.SemanticsActions.SetProgress
            ) {
                assertTrue(it(.5f))
            }
            compose.onNodeWithText("45:00").assertIsDisplayed()
            compose.runOnIdle { assertEquals(1, scrubFinished) }
        }
    }

    @Test
    fun emptyLibraryOffersSettings() {
        var selected = false
        compose.setContent {
            LionLibraryTheme {
                CompositionLocalProvider(
                    LocalDensity provides Density(LocalDensity.current.density, 2f)
                ) {
                    LibraryScreen(
                        LibraryState(isLoading = false),
                        {},
                        { _, _ -> },
                        { selected = true },
                    )
                }
            }
        }
        compose.onNodeWithText("Open Settings").performClick()
        compose.runOnIdle { assertTrue(selected) }
        compose.snapshot("library-large-text")
    }

    @Test
    fun watchlistActionIsVisibleAndIndependentOfOpeningTitle() {
        val item =
            MediaItem(
                id = 4,
                tmdbId = null,
                title = "Example",
                originalTitle = null,
                overview = null,
                posterPath = null,
                backdropPath = null,
                genres = null,
                rating = null,
                year = null,
                mediaType = MediaType.MOVIE,
                matchConfidence = 1f,
                isUnidentified = false,
                lastUpdated = 1,
            )
        var action: LibraryAction? = null
        var opened = false
        compose.setContent {
            LionLibraryTheme {
                LibraryScreen(
                    LibraryState(isLoading = false, items = listOf(item)),
                    { action = it },
                    { _, _ -> opened = true },
                    {},
                )
            }
        }
        compose.onNodeWithContentDescription("Add to watchlist").performClick()
        compose.onAllNodesWithText("Example").assertCountEquals(1)
        compose.runOnIdle {
            assertEquals(LibraryAction.ToggleItemWatchlist(4), action)
            assertFalse(opened)
        }
    }

    @Test
    fun settingsKeepOnlyTwoFoldersAndNoRepairOrOnboarding() {
        compose.setContent { LionLibraryTheme { SettingsScreen(SettingsState(), {}, {}, {}) } }
        compose.onNodeWithText("Movies folder").assertExists()
        compose.onNodeWithText("Shows folder").assertExists()
        compose.onNodeWithText("Set up library").assertDoesNotExist()
        compose.onNodeWithText("Library health").assertDoesNotExist()
        compose.snapshot("settings-simple")
    }

    @Test
    fun settingsLinkToTheRepositoryAndBothCreators() {
        val opened = mutableListOf<String>()
        compose.setContent {
            LionLibraryTheme {
                SettingsScreen(SettingsState(), {}, {}, {}, onOpenLink = { opened.add(it) })
            }
        }
        compose.onNodeWithText("Creators").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Star LionLibrary on GitHub").performScrollTo().performClick()
        compose.onNodeWithText("Follow Jayacharan").performScrollTo().performClick()
        compose.onNodeWithText("Follow Nisith").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(
                listOf(
                    "https://github.com/NISomSOM/LionLibrary",
                    "https://github.com/JayacharanR",
                    "https://github.com/NISomSOM",
                ),
                opened,
            )
        }
    }

    @Test
    fun movieRatingsKeepTheLetterboxdScoreReadableAndLinkReachableAtLargeText() {
        val letterboxdRating = 4.1f
        val item =
            MediaItem(
                id = 4,
                tmdbId = 7,
                title = "Example movie",
                originalTitle = null,
                overview = "Example overview",
                posterPath = null,
                backdropPath = null,
                genres = "Animation, Drama",
                rating = 7.7f,
                year = 2023,
                mediaType = MediaType.MOVIE,
                matchConfidence = 1f,
                isUnidentified = false,
                lastUpdated = 1,
                duration = 75,
                certification = "NR",
                letterboxdRating = letterboxdRating,
            )
        var opened: Pair<Long, TitleRatingSite>? = null
        compose.setContent {
            LionLibraryTheme {
                CompositionLocalProvider(
                    LocalDensity provides Density(LocalDensity.current.density, 2f)
                ) {
                    androidx.compose.foundation.layout.Box(Modifier.width(360.dp)) {
                        com.singam.lionlibrary.presentation.details.DetailsScreen(
                            com.singam.lionlibrary.presentation.details.DetailsState(
                                media = item,
                                isLoading = false,
                            ),
                            onAction = {},
                            onRatingClick = { media, site -> opened = media.id to site },
                        )
                    }
                }
            }
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val label = context.getString(R.string.ui_letterboxd)
        val score = context.getString(R.string.rating_value, letterboxdRating)
        val ratingsRow =
            compose.onNode(
                SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange) and
                    hasAnyDescendant(hasContentDescription(label))
            )
        ratingsRow.performScrollTo().assertIsDisplayed()
        val button = compose.onNodeWithContentDescription(label)
        button.performScrollTo().assertIsDisplayed()
        val scoreNode =
            compose.onNode(
                hasText(score) and hasAnyAncestor(hasContentDescription(label)),
                useUnmergedTree = true,
            )
        scoreNode.assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        scoreNode.performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
            assertTrue(it(layouts))
        }
        val layout = layouts.single()
        assertEquals(1, layout.lineCount)
        val lastGlyph = layout.getBoundingBox(score.lastIndex)
        val geometry =
            "size=${layout.size}, visibleEnd=${layout.getLineEnd(0, true)}, lastGlyph=$lastGlyph"
        assertEquals(geometry, score.length, layout.getLineEnd(0, true))
        // Float glyph advances can exceed their rounded Int layout width by a fraction
        // of a pixel. Check real clipping, with at most one raster pixel of tolerance.
        assertTrue(geometry, lastGlyph.right <= layout.size.width + 1f)
        button.performClick()
        compose.runOnIdle {
            assertEquals(item.id to TitleRatingSite.LETTERBOXD, opened)
        }
        compose.snapshot("details-large-text-ratings")
    }

    @Test
    fun missingLogoKeepsReadableTitle() {
        compose.setContent {
            LionLibraryTheme { ArtworkTitle("Knapsack Kid", "/missing/logo.png") }
        }
        compose.onNodeWithText("Knapsack Kid").assertIsDisplayed()
    }

    @Test
    fun artworkPublishedAtTheSamePathReloadsAndCorruptLogoFallsBack() {
        val context =
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val file = java.io.File.createTempFile("logo-ui-", ".png", context.cacheDir)
        file.delete()
        val revision = androidx.compose.runtime.mutableLongStateOf(0L)
        try {
            compose.setContent {
                LionLibraryTheme(artworkRevision = revision.longValue) {
                    ArtworkTitle("Example title", file.path)
                }
            }
            compose.onNodeWithText("Example title").assertIsDisplayed()
            val image =
                android.graphics.Bitmap.createBitmap(4, 4, android.graphics.Bitmap.Config.ARGB_8888)
            file.outputStream().use {
                image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
            image.recycle()
            compose.runOnIdle { revision.longValue++ }
            compose.waitUntil(5000) {
                compose.onAllNodesWithText("Example title").fetchSemanticsNodes().isEmpty()
            }
            // Publishing an unrelated image leaves this file/request unchanged.
            // The prior implementation reset its fallback but received no new success callback.
            compose.runOnIdle { revision.longValue++ }
            compose.waitForIdle()
            compose.onNodeWithText("Example title").assertDoesNotExist()
            file.writeText("corrupt image")
            compose.runOnIdle { revision.longValue++ }
            compose.onNodeWithText("Example title").assertIsDisplayed()
        } finally {
            check(file.canonicalFile.parentFile == context.cacheDir.canonicalFile)
            file.delete()
        }
    }

    @Test
    fun minimizeKeepsTheVideoMountedAndHidesFullPlayerControls() {
        var compact by mutableStateOf(false)
        var surfaceMounts = 0
        var surfaceDisposals = 0
        compose.setContent {
            LionLibraryTheme {
                PlayerScreen(
                    state = PlayerState(showControls = true),
                    positionMs = { 0L },
                    videoSurface = {
                        DisposableEffect(Unit) {
                            surfaceMounts++
                            onDispose { surfaceDisposals++ }
                        }
                        Box(Modifier.fillMaxSize().testTag("mini-player-video"))
                    },
                    onAction = {},
                    onBack = {},
                    compact = compact,
                    onMinimize = { compact = true },
                )
            }
        }
        compose.onNodeWithContentDescription("Minimize player").performClick()
        compose.onNodeWithTag("mini-player-video").assertIsDisplayed()
        compose.onNodeWithTag("player-gestures").assertDoesNotExist()
        compose.onNodeWithContentDescription("Minimize player").assertDoesNotExist()
        compose.onNodeWithContentDescription("Back").assertDoesNotExist()
        compose.runOnIdle { compact = false }
        compose.onNodeWithContentDescription("Minimize player").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(1, surfaceMounts)
            assertEquals(0, surfaceDisposals)
        }
    }

    @Test
    fun playerTopBarKeepsInfoNextToExternalAndKeepsTheLockInItsSlot() {
        var state by
            androidx.compose.runtime.mutableStateOf(
                PlayerState(showControls = true, videoPath = "content://fixture/video")
            )
        var externalRequests = 0
        var openedPanel = PlayerPanel.NONE
        compose.setContent {
            LionLibraryTheme {
                PlayerScreen(
                    state = state,
                    positionMs = { 0L },
                    videoSurface = {},
                    onAction = { action ->
                        when (action) {
                            is PlayerAction.OnLockChange ->
                                state =
                                    state.copy(
                                        isLocked = action.isLocked,
                                        showControls = !action.isLocked,
                                    )
                            is PlayerAction.OnControlsVisibilityChanged ->
                                state = state.copy(showControls = action.isVisible)
                            is PlayerAction.OnPanelChange -> openedPanel = action.panel
                            PlayerAction.OnExternalFallback -> externalRequests++
                            else -> Unit
                        }
                    },
                    onBack = {},
                    clockTime = "12:05PM",
                )
            }
        }

        val lock = compose.onNodeWithContentDescription("Lock controls")
        val unlock = compose.onNodeWithContentDescription("Unlock")
        val external = compose.onNodeWithContentDescription("Open External")
        val info = compose.onNodeWithContentDescription("Info")
        val back = compose.onNodeWithContentDescription("Back")
        val clock = compose.onNodeWithText("12:05PM")
        val video = compose.onNodeWithTag("player-gestures")
        val lockBounds = lock.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val externalBounds = external.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val infoBounds = info.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val backBounds = back.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val clockBounds = clock.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val videoCenter = video.fetchSemanticsNode().boundsInRoot.center
        assertTrue(lockBounds.center.x > videoCenter.x)
        assertTrue(lockBounds.center.y < videoCenter.y)
        assertTrue(externalBounds.right <= lockBounds.left)
        assertTrue(infoBounds.right <= externalBounds.left)
        assertEquals(lockBounds.top, infoBounds.top)
        assertTrue(backBounds.right <= clockBounds.left)
        assertTrue(clockBounds.center.x < videoCenter.x)
        assertTrue(clockBounds.center.y in backBounds.top..backBounds.bottom)
        info.performClick()
        external.performClick()
        compose.runOnIdle {
            assertEquals(PlayerPanel.INFO, openedPanel)
            assertEquals(1, externalRequests)
        }

        lock.performClick()
        unlock.assertDoesNotExist()
        video.performTouchInput { click(center) }
        assertEquals(lockBounds, unlock.assertIsDisplayed().fetchSemanticsNode().boundsInRoot)
        external.assertDoesNotExist()
        info.assertDoesNotExist()
        clock.assertDoesNotExist()

        unlock.performClick()
        lock.assertIsDisplayed()
        external.assertIsDisplayed()
        info.assertIsDisplayed()
        clock.assertIsDisplayed()
    }

    @Test
    fun verticalDragMovesVisibleSubtitlesWithoutTakingOverOtherSwipes() {
        var locked by androidx.compose.runtime.mutableStateOf(false)
        var cueVisible = true
        var subtitleSteps = 0f
        var episodeSwipes = 0
        compose.setContent {
            LionLibraryTheme {
                PlayerScreen(
                    state =
                        PlayerState(
                            showControls = false,
                            isEpisode = true,
                            isLocked = locked,
                            supportsSubtitlePosition = true,
                        ),
                    positionMs = { 0L },
                    videoSurface = {},
                    onAction = { action ->
                        when (action) {
                            is PlayerAction.OnSubtitlePositionChange ->
                                subtitleSteps += action.delta
                            PlayerAction.OnPanelChange(PlayerPanel.EPISODES) -> episodeSwipes++
                            else -> Unit
                        }
                    },
                    onBack = {},
                    subtitleHitTest = { _, _, result ->
                        result(SubtitleHit(600).takeIf { cueVisible })
                    },
                )
            }
        }

        val video = compose.onNodeWithTag("player-gestures")
        video.performTouchInput {
            swipe(start = center, end = center.copy(y = center.y - height * .2f))
        }
        compose.runOnIdle {
            assertTrue(subtitleSteps > 0f)
            assertEquals(0, episodeSwipes)
        }
        video.performTouchInput {
            swipe(start = center, end = center.copy(y = center.y + height * .2f))
        }
        compose.runOnIdle {
            assertEquals(0f, subtitleSteps, .01f)
            cueVisible = false
        }
        video.performTouchInput {
            swipe(start = center, end = center.copy(y = center.y - height * .2f))
        }
        compose.runOnIdle {
            assertEquals(1, episodeSwipes)
            assertEquals(0f, subtitleSteps, .01f)
            cueVisible = true
            locked = true
        }
        video.performTouchInput {
            swipe(start = center, end = center.copy(y = center.y - height * .2f))
        }
        compose.runOnIdle {
            assertEquals(1, episodeSwipes)
            assertEquals(0f, subtitleSteps, .01f)
        }
    }

    @Test
    fun doubleTapDurationSlidersOfferHundredthsAndSaveOnlyTheirOwnDirection() {
        var preferences by androidx.compose.runtime.mutableStateOf(PlayerGesturePreferences())
        compose.setContent {
            LionLibraryTheme {
                SettingsScreen(
                    SettingsState(playerGestures = preferences),
                    { action ->
                        if (action is SettingsAction.OnDoubleTapSeekDurationChange) {
                            preferences =
                                when (action.direction) {
                                    DoubleTapSeekDirection.BACKWARD ->
                                        preferences.copy(
                                            doubleTapBackwardDuration = action.duration
                                        )
                                    DoubleTapSeekDirection.FORWARD ->
                                        preferences.copy(doubleTapForwardDuration = action.duration)
                                }
                        }
                    },
                    {},
                    {},
                )
            }
        }

        val backward = compose.onNodeWithContentDescription("Backward double-tap jump length")
        val forward = compose.onNodeWithContentDescription("Forward double-tap jump length")
        val stops = listOf(5, 10, 20, 30, 60, 120)
        backward.performScrollTo().assertIsDisplayed()
        for (seconds in stops) {
            backward.performSemanticsAction(SemanticsActions.SetProgress) {
                assertTrue(it(seconds.toFloat()))
            }
            backward.assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.StateDescription,
                    "${seconds}.00 seconds",
                )
            )
        }
        forward
            .performScrollTo()
            .assert(
                SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "10.00 seconds")
            )
            .performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(60f)) }

        compose.runOnIdle {
            assertEquals(DoubleTapSeekDuration.SECONDS_120, preferences.doubleTapBackwardDuration)
            assertEquals(DoubleTapSeekDuration.SECONDS_60, preferences.doubleTapForwardDuration)
            preferences = preferences.copy(doubleTapSeekForward = false)
        }
        forward
            .assertIsNotEnabled()
            .assert(
                SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "60.00 seconds")
            )
    }

    @Test
    fun playerGestureSwitchesGateOnlyTheirOwnGestures() {
        var gestures by
            androidx.compose.runtime.mutableStateOf(
                PlayerGesturePreferences(
                    doubleTapSeekBackward = false,
                    holdForDoubleSpeed = false,
                    doubleTapForwardDuration = DoubleTapSeekDuration.SECONDS_120,
                )
            )
        val actions = mutableListOf<PlayerAction>()
        compose.setContent {
            LionLibraryTheme {
                PlayerScreen(
                    state =
                        PlayerState(isPlaying = true, showControls = false, durationMs = 90_000),
                    positionMs = { 45_000L },
                    videoSurface = {},
                    onAction = { actions.add(it) },
                    onBack = {},
                    gestures = gestures,
                )
            }
        }

        val video = compose.onNodeWithTag("player-gestures")
        fun doubleTapSides() {
            video.performTouchInput { doubleClick(center.copy(x = width * .2f)) }
            video.performTouchInput { doubleClick(center.copy(x = width * .8f)) }
        }
        fun swipeBothWays() {
            video.performTouchInput {
                swipe(start = center, end = center.copy(x = width * .75f))
                swipe(start = center, end = center.copy(x = width * .25f))
            }
        }

        doubleTapSides()
        compose.onNodeWithText("+120.00 s").assertIsDisplayed()
        video.performTouchInput { doubleClick(center) }
        video.performTouchInput { longClick(center) }
        swipeBothWays()
        compose.runOnIdle {
            assertEquals(
                listOf(PlayerAction.OnSeekBy(120_000L)),
                actions.filterIsInstance<PlayerAction.OnSeekBy>(),
            )
            assertTrue(actions.contains(PlayerAction.OnPlayPause))
            assertTrue(actions.none { it is PlayerAction.OnHoldSpeedChange })
            val targets = actions.filterIsInstance<PlayerAction.OnScrub>().map { it.positionMs }
            assertTrue(targets.any { it > 45_000 } && targets.any { it < 45_000 })
            actions.clear()
            gestures =
                PlayerGesturePreferences(
                    doubleTapSeekForward = false,
                    swipeSeek = false,
                    doubleTapBackwardDuration = DoubleTapSeekDuration.SECONDS_30,
                )
        }

        doubleTapSides()
        compose.onNodeWithText("−30.00 s").assertIsDisplayed()
        video.performTouchInput { longClick(center) }
        swipeBothWays()
        compose.runOnIdle {
            assertEquals(
                listOf(PlayerAction.OnSeekBy(-30_000L)),
                actions.filterIsInstance<PlayerAction.OnSeekBy>(),
            )
            assertEquals(
                listOf(PlayerAction.OnHoldSpeedChange(true), PlayerAction.OnHoldSpeedChange(false)),
                actions.filterIsInstance<PlayerAction.OnHoldSpeedChange>(),
            )
            assertTrue(actions.none { it is PlayerAction.OnScrub || it == PlayerAction.OnScrubEnd })
        }
    }

    @Test
    fun playerVolumeFeedbackStaysVisibleWhenButtonsRepeatAtTheLimit() {
        val volumeButtons = MutableSharedFlow<Float>(extraBufferCapacity = 1)
        compose.setContent {
            LionLibraryTheme {
                PlayerScreen(
                    state = PlayerState(isPlaying = true, showControls = false),
                    positionMs = { 0L },
                    videoSurface = {},
                    onAction = {},
                    onBack = {},
                    buttonVolumeLevels = volumeButtons,
                )
            }
        }

        val indicator = compose.onNodeWithText("100%")
        indicator.assertDoesNotExist()
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { assertTrue(volumeButtons.tryEmit(1f)) }
        compose.mainClock.advanceTimeBy(500)
        indicator.assertIsDisplayed()

        compose.runOnIdle { assertTrue(volumeButtons.tryEmit(1f)) }
        compose.mainClock.advanceTimeBy(400)
        indicator.assertIsDisplayed()

        compose.mainClock.autoAdvance = true
        compose.waitUntil(2_000) {
            compose.onAllNodesWithText("100%").fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun playbackFailureHasRetryAndExternalRecovery() {
        var action: PlayerAction? = null
        compose.setContent {
            LionLibraryTheme {
                PlayerScreen(
                    PlayerState(
                        failure = UiText.Resource(R.string.playback_failure),
                        videoPath = "content://fixture/video",
                    ),
                    { 0L },
                    {},
                    { action = it },
                    {},
                )
            }
        }
        compose.onNodeWithText("Retry").performClick()
        compose.runOnIdle { assertEquals(PlayerAction.Retry, action) }
        compose.onNodeWithText("Open externally").assertHasClickAction()
        compose.snapshot("player-error")
    }
}
