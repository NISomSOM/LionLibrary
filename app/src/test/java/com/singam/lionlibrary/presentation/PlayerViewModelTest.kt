package com.singam.lionlibrary.presentation

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.singam.lionlibrary.domain.model.*
import com.singam.lionlibrary.domain.repository.*
import com.singam.lionlibrary.domain.usecase.LaunchPlayerUseCase
import com.singam.lionlibrary.presentation.player.PlayerAction
import com.singam.lionlibrary.presentation.player.PlayerEvent
import com.singam.lionlibrary.presentation.player.PlayerPanel
import com.singam.lionlibrary.presentation.player.PlayerViewModel
import com.singam.lionlibrary.presentation.player.engine.*
import com.singam.lionlibrary.testing.FakeSettingsRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * JVM tests with fake engines (Robolectric only for `Uri`). Break vectors: hold-to-2x while locked,
 * paused or failed; a speed picked during the hold being lost or applied too early; release without
 * hold; position ticks leaking into the main state; chapters not reaching the seek bar; anime
 * defaults; a manual subtitle choice not remembered; completion not saved before auto-next; and an
 * untouched file creating history on exit; the player staying open after a movie or a show's final
 * episode. Routing risks: stale VLC entries after adding a decoder, an explicit VLC override, and a
 * decoder failure losing the position or repeatedly reopening VLC.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class PlayerViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = PlaybackFake()
    private val factory = EngineFactoryFake()
    private val preferences = TrackPreferencesFake()
    private lateinit var vm: PlayerViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /**
     * runTest drains the scheduler when the body ends; the player's 500 ms ticker never idles, so
     * the ViewModel scope is cancelled inside the body.
     */
    private fun playerTest(body: suspend TestScope.() -> Unit) =
        runTest(dispatcher) {
            try {
                body()
            } finally {
                if (::vm.isInitialized) vm.viewModelScope.cancel()
            }
        }

    private fun TestScope.start(
        type: MediaType = MediaType.TV_SHOW,
        settings: FakeSettingsRepository = FakeSettingsRepository(),
        onlineSegments: List<SkipSegment> = emptyList(),
        subtitles: OnlineSubtitleRepository? = null,
        navigator: DialogueNavigator? = null,
    ): EngineFake {
        createPlayer(type, settings, onlineSegments, subtitles, navigator)
        return factory.engines.last()
    }

    private fun TestScope.createPlayer(
        type: MediaType,
        settings: FakeSettingsRepository,
        onlineSegments: List<SkipSegment>,
        subtitles: OnlineSubtitleRepository?,
        navigator: DialogueNavigator?,
    ) {
        vm =
            PlayerViewModel(
                SavedStateHandle(mapOf("mediaType" to type.name, "mediaId" to 11L)),
                repository.also { it.type = type },
                object : LaunchPlayerUseCase {
                    override fun invoke(fileUri: Uri, positionMs: Long) = Intent()
                },
                settings.apply { onlineSkipTimes.value = onlineSegments.isNotEmpty() },
                factory,
                object : PlaybackAudioFocus {
                    override fun request(onLoss: () -> Unit) = true

                    override fun abandon() {}
                },
                preferences,
                object : SkipSegmentRepository {
                    override suspend fun onlineSegments(
                        key: SkipLookupKey,
                        durationMs: Long,
                        types: Set<SkipSegmentType>,
                        chapters: () -> List<PlaybackChapter>,
                    ): OperationResult<List<SkipSegment>, DataError> =
                        OperationResult.Success(onlineSegments)
                },
                subtitles,
                dialogueNavigator = navigator,
            )
        runCurrent()
    }

    @Test
    fun retryLooksUpTheOriginalRouteAfterAnInitialMiss() = playerTest {
        repository.missing = true
        createPlayer(MediaType.TV_SHOW, FakeSettingsRepository(), emptyList(), null, null)
        assertNotNull(vm.state.value.failure)
        assertNull(vm.state.value.videoPath)
        assertTrue(factory.engines.isEmpty())

        repository.missing = false
        vm.onAction(PlayerAction.Retry)
        runCurrent()

        assertNull(vm.state.value.failure)
        assertEquals(11L, vm.state.value.episodeId)
        assertTrue(factory.engines.single().state.value.isPlaying)
    }

    @Test
    fun retryResolvesTheSelectedEpisodeAfterItsFileBecomesAvailable() = playerTest {
        start()
        repository.unavailableEpisode = 14L
        vm.onAction(PlayerAction.OnEpisodeSelect(14))
        runCurrent()
        assertNotNull(vm.state.value.failure)
        assertNull(vm.state.value.videoPath)

        repository.unavailableEpisode = null
        vm.onAction(PlayerAction.Retry)
        runCurrent()

        assertNull(vm.state.value.failure)
        assertEquals(14L, vm.state.value.episodeId)
        assertEquals("content://fixture/14", vm.state.value.videoPath)
        assertTrue(vm.state.value.isPlaying)
    }

    @Test
    fun dialogueSwipeUsesSelectedTrackAndDelayWithoutResuming() = playerTest {
        val starts = listOf(100L, 420L, 800L)
        val engine =
            start(
                navigator =
                    DialogueNavigator { _, track, time, step ->
                        assertEquals(1, track)
                        starts.adjacentStart(time, step)
                    }
            )
        engine.discoverTracks()
        engine.emit { it.copy(isSeekable = true) }
        runCurrent()
        vm.onAction(PlayerAction.Pause)
        vm.onAction(PlayerAction.OnSubtitleDelayChange(70))
        vm.onAction(PlayerAction.OnDialogueSwipe(470, DialogueStep.NEXT))
        runCurrent()
        assertEquals(490L, engine.position)
        vm.onAction(PlayerAction.OnDialogueSwipe(vm.subtitleClock(), DialogueStep.PREVIOUS))
        runCurrent()
        assertEquals(170L, engine.position)
        vm.onAction(PlayerAction.OnSubtitleDelayChange(-140))
        vm.onAction(PlayerAction.OnDialogueSwipe(370, DialogueStep.NEXT))
        runCurrent()
        assertEquals(730L, engine.position)
        vm.onAction(PlayerAction.OnDialogueSwipe(600, DialogueStep.LAST_STARTED))
        runCurrent()
        assertEquals(350L, engine.position)
        assertFalse(engine.state.value.isPlaying)
    }

    @Test
    fun dialogueStepsUseTheDisplayedLineThenThePendingTargetWhenDecoderLags() = playerTest {
        val starts = listOf(100L, 420L, 800L)
        val engine =
            start(
                navigator =
                    DialogueNavigator { _, _, time, step ->
                        starts.adjacentStart(time, step)
                    }
            )
        engine.discoverTracks()
        engine.emit { it.copy(isSeekable = true) }
        runCurrent()
        vm.onAction(PlayerAction.OnSubtitleDelayChange(70))
        engine.position = 505L
        assertEquals(505L, vm.subtitleClock())
        engine.visibleSubtitleStartMs = 100L
        assertEquals(170L, vm.subtitleClock())
        vm.onAction(PlayerAction.OnDialogueSwipe(vm.subtitleClock(), DialogueStep.NEXT))
        runCurrent()
        assertEquals(490L, engine.position)
        vm.onAction(PlayerAction.OnDialogueSwipe(vm.subtitleClock(), DialogueStep.NEXT))
        runCurrent()
        assertEquals(870L, engine.position)
    }

    @Test
    fun lateSubtitleLookupCannotUndoANewerSeek() = playerTest {
        val result = CompletableDeferred<Long>()
        val engine = start(navigator = DialogueNavigator { _, _, _, _ -> result.await() })
        engine.discoverTracks()
        engine.emit { it.copy(isSeekable = true) }
        runCurrent()
        vm.onAction(PlayerAction.OnDialogueSwipe(100, DialogueStep.NEXT))
        runCurrent()
        vm.onAction(PlayerAction.OnSeek(650))
        result.complete(400L)
        runCurrent()
        assertEquals(650L, engine.position)
    }

    @Test
    fun rechecksPreviouslyVlcEpisodeWhenItsAudioIsNowSupported() = playerTest {
        repository.preferredEngine = EngineType.LIBVLC
        repository.exoSupported = true

        assertEquals(EngineType.EXOPLAYER, start().engineType)
    }

    @Test
    fun staysOnVlcWhenExistingEpisodeStillNeedsIt() = playerTest {
        repository.preferredEngine = EngineType.LIBVLC

        assertEquals(EngineType.LIBVLC, start().engineType)
    }

    @Test
    fun decoderFailureOpensVlcAtCurrentPositionAndDoesNotLoop() = playerTest {
        val exo = start()
        exo.position = 650L
        exo.emit { it.copy(error = PlaybackFailure.DECODER, isPlaying = false) }
        runCurrent()

        val vlc = factory.engines.last()
        assertEquals(EngineType.LIBVLC, vlc.engineType)
        assertEquals(650L, vlc.position)
        assertTrue(exo.released)

        vlc.emit { it.copy(error = PlaybackFailure.DECODER, isPlaying = false) }
        runCurrent()
        assertEquals(2, factory.engines.size)
        assertNotNull(vm.state.value.failure)
    }

    @Test
    fun downloadedSubtitleOverridesOffAndSavedFilesSwitchWhilePaused() = playerTest {
        val source = SubtitleRepositoryFake()
        val engine = start(subtitles = source)
        vm.onAction(PlayerAction.SelectSubtitle(null))
        vm.onAction(PlayerAction.OnPanelChange(PlayerPanel.SUBTITLE_FILES))
        runCurrent()
        assertEquals(true, vm.state.value.subtitleFiles.configured)
        vm.onAction(PlayerAction.SearchSubtitles("Show", "en"))
        runCurrent()
        assertEquals(source.results, vm.state.value.subtitleFiles.results)
        vm.onAction(PlayerAction.OnSpeedSelect(1.5f))
        engine.position = 650L
        vm.onAction(PlayerAction.DownloadSubtitle(source.results.first()))
        runCurrent()
        assertEquals(source.downloaded.single().uri, engine.sidecar?.toString())
        assertEquals(false, preferences.saved[1L]?.subtitlesOff)
        assertEquals(true, preferences.saved[1L]?.subtitle?.isExternal)
        assertEquals("sidecar", engine.selectedSubtitle)
        assertEquals(650L, engine.position)
        assertEquals(1.5f, engine.speed)
        assertTrue(engine.state.value.isPlaying)

        vm.onAction(PlayerAction.DownloadSubtitle(source.results.last()))
        runCurrent()
        assertEquals(2, vm.state.value.subtitleFiles.saved.size)
        vm.onAction(PlayerAction.Pause)
        runCurrent()
        vm.onAction(PlayerAction.SelectSubtitleFile(source.downloaded.first()))
        runCurrent()
        assertEquals(source.downloaded.first().uri, engine.sidecar?.toString())
        assertEquals(650L, engine.position)
        assertFalse(engine.state.value.isPlaying)
        assertEquals(1, factory.engines.size)
    }

    @Test
    fun downloadWaitsForPermissionToTheExistingLibraryFolder() = playerTest {
        val expected = SubtitleWriteFolder("content://fixture/tree/allowed", "Movies")
        val source = SubtitleRepositoryFake().apply { writeFolder = expected }
        start(subtitles = source)
        vm.onAction(PlayerAction.SearchSubtitles("Show", "EN"))
        runCurrent()
        vm.onAction(PlayerAction.DownloadSubtitle(source.results.first()))
        runCurrent()
        assertEquals(expected, vm.state.value.subtitleFiles.writeFolder)
        assertTrue(source.downloaded.isEmpty())

        vm.onAction(PlayerAction.SubtitleFolderPicked("content://fixture/tree/different"))
        runCurrent()
        assertEquals(SubtitleError.FOLDER_SELECTION, vm.state.value.subtitleFiles.error)
        assertTrue(source.downloaded.isEmpty())

        vm.onAction(PlayerAction.DownloadSubtitle(source.results.first()))
        runCurrent()
        vm.onAction(PlayerAction.SubtitleFolderPicked(expected.uri))
        runCurrent()
        assertNull(vm.state.value.subtitleFiles.writeFolder)
        assertEquals(1, source.downloaded.size)
    }

    @Test
    fun showChoicesSurviveEpisodeChangeAndReopeningOnVlc() = playerTest {
        val first = start()
        first.discoverTracks()
        runCurrent()
        vm.onAction(PlayerAction.SelectAudio("japanese"))
        vm.onAction(PlayerAction.OnSubtitleLanguageFilter("en"))
        vm.onAction(PlayerAction.OnSubtitleScaleChange(0.2f))
        vm.onAction(PlayerAction.OnSubtitlePositionChange(3f))
        vm.onAction(PlayerAction.OnAudioDelayChange(120))
        vm.onAction(PlayerAction.OnSubtitleDelayChange(-240))
        vm.onAction(PlayerAction.OnAspectCycle)
        vm.onAction(PlayerAction.SelectSubtitle("signs"))
        vm.onAction(PlayerAction.OnPlayNext)
        runCurrent()
        assertEquals(12L, vm.state.value.episodeId)
        fun verify(engine: EngineFake) {
            engine.discoverTracks()
            runCurrent()
            assertEquals("japanese", engine.selectedAudio)
            assertEquals("signs", engine.selectedSubtitle)
            assertEquals("en", vm.state.value.subtitleLanguageFilter)
            assertEquals(1.2f, engine.lastScale)
            assertEquals(3f, engine.lastSubtitlePosition)
            assertEquals(120L, engine.audioOffset)
            assertEquals(-240L, engine.textOffset)
            assertEquals(AspectMode.FILL, engine.lastAspect)
            assertEquals(AspectMode.FILL, vm.state.value.aspectMode)
        }
        verify(factory.engines.last())
        vm.viewModelScope.cancel()
        val encoded = kotlinx.serialization.json.Json.encodeToString(preferences.saved.getValue(1L))
        preferences.saved[1L] =
            kotlinx.serialization.json.Json.decodeFromString<TrackPreference>(encoded)
        verify(start(settings = FakeSettingsRepository().apply { setForceLibVlc(true) }))
        vm.onAction(PlayerAction.SelectSubtitle(null))
        vm.onAction(PlayerAction.OnAspectCycle)
        vm.onAction(PlayerAction.OnAudioDelayReset)
        vm.onAction(PlayerAction.OnSubtitleDelayReset)
        vm.viewModelScope.cancel()
        val reopened = start()
        reopened.discoverTracks()
        runCurrent()
        assertNull(reopened.selectedSubtitle)
        assertEquals(AspectMode.ZOOM, reopened.lastAspect)
        assertEquals(0L, reopened.audioOffset)
        assertEquals(0L, reopened.textOffset)
        assertEquals(1.2f, reopened.lastScale)
        vm.onAction(PlayerAction.OnAspectCycle)
        runCurrent()
        assertEquals(AspectMode.FIT.name, preferences.saved[1L]?.aspectMode)
    }

    @Test
    fun unrelatedShowAndLegacyTrackRecordKeepDefaults() = playerTest {
        preferences.saved[1L] =
            kotlinx.serialization.json.Json.decodeFromString<TrackPreference>(
                """{"subtitlesOff":true}"""
            )
        val one = start()
        assertEquals(1f, one.lastScale)
        vm.onAction(PlayerAction.OnAspectCycle)
        vm.onAction(PlayerAction.OnSubtitleScaleChange(0.4f))
        vm.onAction(PlayerAction.OnAudioDelayChange(500))
        vm.viewModelScope.cancel()
        repository.showId = 2
        val two = start()
        two.discoverTracks()
        runCurrent()
        assertEquals(AspectMode.FIT, two.lastAspect)
        assertEquals(1f, two.lastScale)
        assertEquals(0L, two.audioOffset)
        assertEquals("full", two.selectedSubtitle)
        assertEquals(true, preferences.saved[1L]?.subtitlesOff)
        assertNull(preferences.saved[2L])
    }

    @Test
    fun closingDuringARapidAdjustmentKeepsTheFinalValue() = playerTest {
        start()
        val gate = CompletableDeferred<Unit>()
        preferences.writeGate = gate
        vm.onAction(PlayerAction.OnSubtitlePositionChange(1f))
        vm.onAction(PlayerAction.OnSubtitlePositionChange(0.5f))
        vm.onAction(PlayerAction.OnAspectCycle)
        vm.viewModelScope.cancel()
        gate.complete(Unit)
        runCurrent()
        assertEquals(1.5f, preferences.saved.getValue(1L).subtitlePosition)
        assertEquals(AspectMode.FILL.name, preferences.saved.getValue(1L).aspectMode)
    }

    @Test
    fun independentSyncStepsAndReset() = playerTest {
        val engine = start()
        vm.onAction(PlayerAction.OnAudioDelayChange(10))
        vm.onAction(PlayerAction.OnSubtitleDelayChange(-10))
        assertEquals(10L, engine.audioOffset)
        assertEquals(-10L, engine.textOffset)
        vm.onAction(PlayerAction.OnAudioDelayReset)
        assertEquals(0L, engine.audioOffset)
        assertEquals(-10L, engine.textOffset)
        vm.onAction(PlayerAction.OnSubtitleDelayReset)
        assertEquals(0L, engine.textOffset)
        assertEquals(1010, DoubleTapSeekDuration.fromStoredSeconds(10, 1010).ticks)
        assertEquals(1000, DoubleTapSeekDuration.fromStoredSeconds(10).ticks)
    }

    @Test
    fun holdPlaysAtDoubleSpeedAndReleaseRestoresTheChosenSpeed() = playerTest {
        val engine = start()
        vm.onAction(PlayerAction.OnSpeedSelect(1.5f))

        vm.onAction(PlayerAction.OnHoldSpeedChange(true))
        assertEquals(2f, engine.speed)
        assertTrue(vm.state.value.isHoldSpeedActive)
        // A speed picked while held is stored but waits for the release.
        vm.onAction(PlayerAction.OnSpeedSelect(1.25f))
        assertEquals(2f, engine.speed)

        vm.onAction(PlayerAction.OnHoldSpeedChange(false))
        assertEquals(1.25f, engine.speed)
        assertFalse(vm.state.value.isHoldSpeedActive)
        assertEquals(1.25f, vm.state.value.playbackSpeed)
    }

    @Test
    fun holdIsIgnoredWhileLockedOrPausedAndReleaseWithoutHoldDoesNothing() = playerTest {
        val engine = start()
        vm.onAction(PlayerAction.OnLockChange(true))
        vm.onAction(PlayerAction.OnHoldSpeedChange(true))
        assertFalse(vm.state.value.isHoldSpeedActive)

        vm.onAction(PlayerAction.OnLockChange(false))
        vm.onAction(PlayerAction.Pause)
        runCurrent()
        vm.onAction(PlayerAction.OnHoldSpeedChange(true))
        assertFalse(vm.state.value.isHoldSpeedActive)

        val before = engine.speedChanges
        vm.onAction(PlayerAction.OnHoldSpeedChange(false))
        assertEquals(before, engine.speedChanges)
    }

    @Test
    fun positionTicksStayOutOfTheMainState() = playerTest {
        val engine = start()
        val stateBefore = vm.state.value

        engine.position = 4_000
        advanceTimeBy(501)
        runCurrent()

        assertEquals(4_000L, vm.positionMs.value)
        assertSame(stateBefore, vm.state.value)
    }

    @Test
    fun hiddenChaptersStillGiveTheSkipIntroButton() = playerTest {
        val engine = start(settings = FakeSettingsRepository().apply { showChapters.value = false })
        val chapters =
            listOf(PlaybackChapter(0, 90_000, "Opening"), PlaybackChapter(90_000, null, "A"))

        engine.position = 10_000
        engine.emit {
            it.copy(
                chapters = chapters,
                durationMs = 1_400_000,
                isSeekable = true,
                playbackState = EnginePlaybackState.READY,
            )
        }
        advanceTimeBy(1_000)
        runCurrent()

        assertFalse(vm.state.value.showChapters)
        assertEquals(chapters, vm.state.value.chapters)
        assertEquals(SkipSegmentType.INTRO, vm.state.value.skipButton)
    }

    private fun TestScope.openingChapterAt(engine: EngineFake, positionMs: Long) {
        engine.position = positionMs
        engine.emit {
            it.copy(
                chapters =
                    listOf(
                        PlaybackChapter(0, 90_000, "Opening"),
                        PlaybackChapter(90_000, null, "A"),
                    ),
                durationMs = 1_400_000,
                isSeekable = true,
                playbackState = EnginePlaybackState.READY,
            )
        }
        advanceTimeBy(600)
        runCurrent()
    }

    @Test
    fun navigationQueriesDoNotBlockPlayback() = playerTest {
        val wait = CompletableDeferred<Unit>()
        repository.adjacentGate = wait
        val engine = start()
        assertTrue(engine.state.value.isPlaying)
        assertFalse(vm.state.value.hasNext)
        wait.complete(Unit)
        runCurrent()
        assertTrue(vm.state.value.hasNext)
    }

    @Test
    fun relativeSeekStartsFromLiveClockAndStacksWhileDecoderIsBusy() = playerTest {
        val engine = start()
        openingChapterAt(engine, 15_000L)
        engine.position = 15_417L
        engine.delaySeek = true
        vm.onAction(PlayerAction.OnSeekBy(10_000L))
        assertEquals(25_417L, vm.positionMs.value)
        vm.onAction(PlayerAction.OnSeekBy(10_000L))
        assertEquals(35_417L, vm.positionMs.value)
        vm.onAction(PlayerAction.OnSeekBy(Long.MAX_VALUE))
        assertEquals(1_400_000L, vm.positionMs.value)
    }

    @Test
    fun relativeSeeksClampAtTheStartAndEndOfTheVideo() = playerTest {
        val engine = start()
        openingChapterAt(engine, 15_000L)
        vm.onAction(PlayerAction.OnSeekBy(-30_000L))
        assertEquals(0L, engine.position)
        vm.onAction(PlayerAction.OnSeekBy(120_000L))
        assertEquals(120_000L, engine.position)
        vm.onAction(PlayerAction.OnSeek(1_390_000L))
        vm.onAction(PlayerAction.OnSeekBy(20_000L))
        assertEquals(1_400_000L, engine.position)
    }

    @Test
    fun aLatePositionSampleDoesNotUndoASeekOrSaveAnUnconfirmedTarget() = playerTest {
        val engine = start()
        openingChapterAt(engine, 120_000)
        engine.delaySeek = true
        vm.onAction(PlayerAction.OnSeek(150_000))
        advanceTimeBy(600)
        runCurrent()
        assertEquals(150_000L, vm.positionMs.value)

        vm.onAction(PlayerAction.Pause)
        assertEquals(120_000L, repository.saved.last().positionMs)

        engine.position = 149_990
        advanceTimeBy(600)
        runCurrent()
        assertEquals(150_000L, vm.positionMs.value)

        engine.position = 150_100
        advanceTimeBy(600)
        runCurrent()
        assertEquals(150_100L, vm.positionMs.value)
    }

    @Test
    fun theIntroSkipsItselfAfterFourSecondsOfPlayback() = playerTest {
        val engine = start()
        openingChapterAt(engine, 10_000)
        assertEquals(SkipSegmentType.INTRO, vm.state.value.skipButton)
        assertTrue(vm.state.value.skipCountdown?.isRunning == true)

        advanceTimeBy(3_000)
        runCurrent()
        assertEquals(10_000L, engine.position)

        advanceTimeBy(1_200)
        runCurrent()
        assertEquals(90_000L, engine.position)
        assertNull(vm.state.value.skipCountdown)
    }

    @Test
    fun tappingThePictureBeforeExpiryKeepsTheManualSkipAvailable() = playerTest {
        val engine = start()
        openingChapterAt(engine, 10_000)
        advanceTimeBy(3_200)
        assertTrue(vm.state.value.skipCountdown?.isRunning == true)
        vm.onAction(PlayerAction.OnPictureTapped)
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(10_000L, engine.position)
        assertNull(vm.state.value.skipCountdown)
        assertEquals(SkipSegmentType.INTRO, vm.state.value.skipButton)

        vm.onAction(PlayerAction.OnSkipSegment)
        assertEquals(90_000L, engine.position)
    }

    @Test
    fun theCountdownHoldsWhilePaused() = playerTest {
        val engine = start()
        openingChapterAt(engine, 10_000)
        vm.onAction(PlayerAction.Pause)
        runCurrent()
        advanceTimeBy(10_000)
        runCurrent()

        assertEquals(10_000L, engine.position)
        assertFalse(vm.state.value.skipCountdown?.isRunning ?: true)
    }

    // A seek while paused must neither skip early nor suppress the countdown on resume.
    @Test
    fun seekingIntoTheIntroStartsTheCountdownWhenPlaybackResumes() = playerTest {
        val engine = start()
        openingChapterAt(engine, 120_000)
        vm.onAction(PlayerAction.Pause)
        runCurrent()
        vm.onAction(PlayerAction.OnSeek(20_000))
        advanceTimeBy(6_000)
        runCurrent()

        assertEquals(20_000L, engine.position)
        assertEquals(SkipSegmentType.INTRO, vm.state.value.skipButton)
        assertFalse(vm.state.value.skipCountdown?.isRunning ?: true)

        vm.onAction(PlayerAction.Play)
        advanceTimeBy(4_200)
        runCurrent()
        assertEquals(90_000L, engine.position)
        assertNull(vm.state.value.skipCountdown)
    }

    @Test
    fun seekingIntoTerminalCreditsCountsDownAndAdvancesOnlyOnce() = playerTest {
        val engine =
            start(
                onlineSegments =
                    listOf(
                        SkipSegment(
                            SkipSegmentType.CREDITS,
                            1_200_000,
                            null,
                            SkipSource.THEINTRODB,
                            isApproximate = true,
                        )
                    )
            )
        engine.emit { it.copy(durationMs = 1_400_000, isSeekable = true) }
        runCurrent()
        vm.onAction(PlayerAction.OnSeek(1_220_000))
        advanceTimeBy(5_000)
        runCurrent()

        assertEquals(12L, vm.state.value.episodeId)
        assertEquals(2, factory.engines.size)
        assertEquals(1, repository.saved.count { it.episodeId == 11L && it.ended })
    }

    @Test
    fun chaptersReachTheState() = playerTest {
        val engine = start()
        assertEquals(SubtitleStyle.MOVIES_AND_TV, factory.subtitleStyle)
        val chapters =
            listOf(PlaybackChapter(0, 90_000, "Opening"), PlaybackChapter(90_000, null, "A"))

        engine.emit { it.copy(chapters = chapters) }
        runCurrent()

        assertEquals(chapters, vm.state.value.chapters)
    }

    @Test
    fun animeDefaultsToJapaneseAudioAndAManualSubtitleChoiceIsRemembered() = playerTest {
        val engine = start(MediaType.ANIME)
        assertEquals(SubtitleStyle.ANIME, factory.subtitleStyle)
        engine.discoverTracks()
        runCurrent()
        assertEquals("japanese", engine.selectedAudio)
        assertEquals("full", engine.selectedSubtitle)

        vm.onAction(PlayerAction.SelectSubtitle("signs"))
        runCurrent()
        assertEquals("signs", engine.selectedSubtitle)
        assertEquals("en · Signs & Songs", preferences.saved[1L]?.subtitle?.label)

        // Later discovery keeps the manual choice.
        engine.discoverTracks()
        runCurrent()
        assertEquals("signs", engine.selectedSubtitle)
    }

    @Test
    fun animeMovieUsesAnimeSubtitleStyleWhenVlcIsForced() = playerTest {
        repository.animeFilm = true
        val settings = FakeSettingsRepository().apply { setForceLibVlc(true) }

        val engine = start(MediaType.MOVIE, settings)

        assertEquals(EngineType.LIBVLC, engine.engineType)
        assertEquals(SubtitleStyle.ANIME, factory.subtitleStyle)
        assertFalse(vm.state.value.isEpisode)
        assertNull(vm.state.value.season)
        assertEquals(0L, vm.state.value.episodeId)
        engine.finish()
        runCurrent()
        assertEquals(PlayerEvent.NavigateBack, vm.events.first())
        assertEquals(11L, repository.saved.first().mediaId)
        assertEquals(0L, repository.saved.first().episodeId)
    }

    // Approximate intros used to have no countdown; credits can start below the old
    // percentage, and a later pause or rewind must not undo the completion already saved.
    @Test
    fun anApproximateIntroAlsoSkipsAfterFourSeconds() = playerTest {
        val engine =
            start(
                onlineSegments =
                    listOf(
                        SkipSegment(
                            SkipSegmentType.INTRO,
                            5_000,
                            50_000,
                            SkipSource.THEINTRODB,
                            isApproximate = true,
                        )
                    )
            )
        engine.position = 10_000
        engine.emit { it.copy(durationMs = 120_000, isSeekable = true) }
        advanceTimeBy(600)
        runCurrent()
        assertTrue(vm.state.value.skipCountdown?.isRunning == true)

        advanceTimeBy(4_100)
        runCurrent()
        assertEquals(50_000L, engine.position)
    }

    @Test
    fun enteringCreditsCompletesTheEpisodeBeforeTheCountdownCanAdvance() = playerTest {
        val engine = start()
        engine.emit {
            it.copy(
                chapters = listOf(PlaybackChapter(1_200_000, null, "Credits")),
                durationMs = 1_400_000,
                isSeekable = true,
            )
        }
        engine.position = 1_199_000
        advanceTimeBy(600)
        runCurrent()
        assertTrue(repository.saved.isEmpty())

        engine.position = 1_200_000
        advanceTimeBy(500)
        runCurrent()
        val completion = repository.saved.single()
        assertTrue(completion.toProgress().completed)
        assertFalse(completion.ended)
        assertEquals(11L, vm.state.value.episodeId)
        assertTrue(vm.state.value.isPlaying)

        vm.onAction(PlayerAction.OnPictureTapped)
        vm.onAction(PlayerAction.OnSeek(1_100_000))
        advanceTimeBy(500)
        runCurrent()
        vm.onAction(PlayerAction.Pause)
        assertTrue(repository.saved.last().toProgress().completed)
        assertEquals(11L, vm.state.value.episodeId)
    }

    @Test
    fun pausingWithAnUnavailableEngineDurationKeepsProgress() = playerTest {
        val engine = start()
        engine.emit { it.copy(durationMs = 120_000) }
        runCurrent()
        engine.position = 30_000
        engine.emit { it.copy(durationMs = 0) }
        runCurrent()
        vm.onAction(PlayerAction.Pause)
        val progress = repository.saved.single().toProgress()
        assertEquals(120_000L, progress.durationMs)
        assertEquals(.25f, progress.progress, 0f)
    }

    @Test
    fun completionIsSavedBeforeTheNextEpisodeOpens() = playerTest {
        val engine = start()
        engine.position = 1_000
        val saved = CompletableDeferred<OperationResult<Unit, DataError>>()
        repository.pendingSave = saved

        engine.finish()
        runCurrent()

        assertTrue(repository.saved.first().ended)
        assertEquals(11L, repository.saved.first().episodeId)
        assertEquals(1, factory.engines.size)
        assertFalse(engine.released)
        saved.complete(OperationResult.Success(Unit))
        runCurrent()
        assertEquals(2L, vm.state.value.session)
        assertTrue(engine.released)
    }

    @Test
    fun finalEpisodeClosesThePlayerAfterSavingCompletion() = playerTest {
        repository.hasNext = false
        val engine = start()
        engine.position = 1_000

        engine.finish()
        runCurrent()

        assertTrue(repository.saved.first().ended)
        assertEquals(PlayerEvent.NavigateBack, vm.events.first())
        assertFalse(engine.released)
    }

    @Test
    fun subtitlePositionIsClampedAndReachesTheEngine() = playerTest {
        val engine = start()

        vm.onAction(PlayerAction.OnSubtitlePositionChange(0.5f))
        assertEquals(0.5f, engine.lastSubtitlePosition)
        repeat(40) { vm.onAction(PlayerAction.OnSubtitlePositionChange(1f)) }
        assertEquals(SubtitleLayout.MAX_POSITION.toFloat(), vm.state.value.subtitlePosition)
        assertEquals(SubtitleLayout.MAX_POSITION.toFloat(), engine.lastSubtitlePosition)
        repeat(40) { vm.onAction(PlayerAction.OnSubtitlePositionChange(-1f)) }
        assertEquals(SubtitleLayout.MIN_POSITION.toFloat(), engine.lastSubtitlePosition)
    }

    @Test
    fun infoShowsFileSizeForTheCurrentEpisodeWithoutWaitingForHdr() = playerTest {
        start()
        vm.onAction(PlayerAction.OnPanelChange(PlayerPanel.INFO))
        runCurrent()
        assertEquals(4_500_000_000L, vm.state.value.info?.fileSizeBytes)
        assertNull(vm.state.value.info?.videoHasHdr)

        repository.hdr.complete(true)
        runCurrent()
        assertEquals(true, vm.state.value.info?.videoHasHdr)
        assertEquals(4_500_000_000L, vm.state.value.info?.fileSizeBytes)

        vm.onAction(PlayerAction.OnPlayNext)
        runCurrent()
        vm.onAction(PlayerAction.OnPanelChange(PlayerPanel.INFO))
        runCurrent()
        assertEquals(12L, vm.state.value.episodeId)
        assertNull(requireNotNull(vm.state.value.info).fileSizeBytes)
    }

    @Test
    fun episodesSheetOpensOnThePlayingSeasonAndAPickPlaysThatEpisode() = playerTest {
        start()

        vm.onAction(PlayerAction.OnPanelChange(PlayerPanel.EPISODES))
        assertEquals(PlayerPanel.EPISODES, vm.state.value.panel)
        assertEquals(1, vm.state.value.episodesSeason)

        vm.onAction(PlayerAction.OnEpisodeSelect(14))
        runCurrent()

        assertEquals(PlayerPanel.NONE, vm.state.value.panel)
        assertEquals(14L, vm.state.value.episodeId)
        assertEquals(2, factory.engines.size)
        assertTrue(factory.engines.first().released)
    }

    @Test
    fun pickingThePlayingEpisodeOnlyClosesTheSheet() = playerTest {
        start()
        vm.onAction(PlayerAction.OnPanelChange(PlayerPanel.EPISODES))

        vm.onAction(PlayerAction.OnEpisodeSelect(11))
        runCurrent()

        assertEquals(PlayerPanel.NONE, vm.state.value.panel)
        assertEquals(1, factory.engines.size)
    }

    @Test
    fun untouchedFileSavesNothingOnPause() = playerTest {
        start()

        vm.onAction(PlayerAction.Pause)

        assertTrue(repository.saved.isEmpty())
    }
}

private class PlaybackFake : PlaybackRepository {
    var type = MediaType.TV_SHOW
    var animeFilm = false
    var hasNext = true
    var missing = false
    var unavailableEpisode: Long? = null
    var pendingSave: Deferred<OperationResult<Unit, DataError>>? = null
    var preferredEngine = EngineType.EXOPLAYER
    var exoSupported = false
    val hdr = CompletableDeferred<Boolean>()
    val saved = mutableListOf<PlaybackSnapshot>()

    var showId = 1L

    private fun first() =
        PlaybackTarget(
            showId,
            11,
            type,
            "Show",
            "content://fixture/one",
            null,
            preferredEngine.name,
            season = 1,
            episode = 1,
            preferJapaneseAudio = type == MediaType.ANIME || animeFilm,
            tmdbId = 1,
        )

    override suspend fun target(type: MediaType, id: Long): PlaybackTarget? {
        if (missing) return null
        if (type == MediaType.MOVIE)
            return first().copy(mediaId = id, episodeId = 0, season = null, episode = null)
        if (id == 11L) return first()
        return first()
            .copy(
                episodeId = id,
                filePath = if (id == unavailableEpisode) null else "content://fixture/$id",
                episode = id.toInt(),
            )
    }

    var adjacentGate: CompletableDeferred<Unit>? = null

    override suspend fun adjacent(target: PlaybackTarget, next: Boolean): PlaybackTarget? {
        adjacentGate?.await()
        return if (next && hasNext && target.episodeId == 11L)
            first().copy(episodeId = 12, filePath = "content://fixture/two", episode = 2)
        else null
    }

    override suspend fun progress(target: PlaybackTarget): WatchProgress? = null

    override suspend fun supportsExoPlayback(target: PlaybackTarget): Boolean = exoSupported

    override suspend fun fileSizeBytes(target: PlaybackTarget) =
        4_500_000_000L.takeIf { target.episodeId == 11L }

    override suspend fun videoHasHdr(target: PlaybackTarget) = hdr.await()

    override fun episodes(showId: Long) = kotlinx.coroutines.flow.flowOf(emptyList<Episode>())

    override fun showProgress(showId: Long) =
        kotlinx.coroutines.flow.flowOf(emptyList<WatchProgress>())

    override fun save(snapshot: PlaybackSnapshot): Deferred<OperationResult<Unit, DataError>> {
        saved += snapshot
        return pendingSave ?: CompletableDeferred(OperationResult.Success(Unit))
    }
}

private class EngineFactoryFake : PlayerEngineFactory {
    val engines = mutableListOf<EngineFake>()
    var subtitleStyle: SubtitleStyle? = null
        private set

    override suspend fun create(type: EngineType, subtitleStyle: SubtitleStyle): LionPlayerEngine {
        this.subtitleStyle = subtitleStyle
        return EngineFake(type).also { engines += it }
    }
}

private class EngineFake(override val engineType: EngineType) : LionPlayerEngine {
    private val mutable = MutableStateFlow(EngineState())
    override val state = mutable.asStateFlow()
    var position = 0L
    var delaySeek = false
    var released = false
    var audioOffset = 0L
    var textOffset = 0L

    override fun setAudioDelay(delayMs: Long) {
        audioOffset = delayMs
    }

    override fun setSubtitleDelay(delayMs: Long) {
        textOffset = delayMs
    }

    var speed = 1f
    var speedChanges = 0
    var lastScale = 0f
    var lastAspect: AspectMode? = null

    override fun setSubtitleScale(scale: Float) {
        lastScale = scale
    }

    override fun setAspectMode(mode: AspectMode) {
        lastAspect = mode
    }

    var lastSubtitlePosition = 0f
    var selectedAudio: String? = null
    var selectedSubtitle: String? = null
    var sidecar: Uri? = null
    private var audio = emptyList<EngineTrackInfo>()
    private var subtitles = emptyList<EngineTrackInfo>()

    override var visibleSubtitleStartMs: Long? = null

    override val currentPositionMs
        get() = position

    override val durationMs
        get() = state.value.durationMs

    fun emit(change: (EngineState) -> EngineState) {
        mutable.value = change(mutable.value)
    }

    override suspend fun setMedia(uri: Uri, subtitleUri: Uri?, startPositionMs: Long) {
        position = startPositionMs
        sidecar = subtitleUri
        if (subtitleUri != null)
            subtitles =
                listOf(EngineTrackInfo("sidecar", "Fixture subtitle", false, isExternal = true))
        mutable.value = EngineState(playbackState = EnginePlaybackState.READY, durationMs = 1_000)
    }

    override fun play() = emit { it.copy(isPlaying = true) }

    override fun pause() = emit { it.copy(isPlaying = false) }

    override fun release() {
        released = true
    }

    override fun seekTo(positionMs: Long) {
        if (!delaySeek) position = positionMs
    }

    override val supportsSubtitleDelay = true
    override val supportsSubtitleScale = true
    override val supportsSubtitlePosition = true

    override fun setSubtitlePosition(steps: Float) {
        lastSubtitlePosition = steps
    }

    override fun setPlaybackSpeed(speed: Float) {
        this.speed = speed
        speedChanges++
    }

    fun discoverTracks() {
        audio =
            listOf(
                EngineTrackInfo("japanese", "ja", false),
                EngineTrackInfo("english", "en", false),
            )
        subtitles =
            listOf(
                EngineTrackInfo("signs", "en · Signs & Songs", false),
                EngineTrackInfo("full", "en · Full dialogue", false),
            )
        emit { it.copy(trackRevision = it.trackRevision + 1) }
    }

    override fun getAudioTracks() = audio

    override fun getSubtitleTracks() = subtitles.map {
        it.copy(isSelected = it.id == selectedSubtitle)
    }

    override fun selectAudioTrack(id: String) {
        selectedAudio = id
    }

    override fun selectSubtitleTrack(id: String?) {
        selectedSubtitle = id
    }

    override fun resetToDefaultTrackSelection() {}

    override fun attachToView(container: ViewGroup) {}

    fun finish() = emit { it.copy(isPlaying = false, playbackState = EnginePlaybackState.ENDED) }
}

internal class SubtitleRepositoryFake(initialKey: String = "fixture-key") :
    OnlineSubtitleRepository {
    val results =
        listOf(
            OnlineSubtitle("/subtitle/a.zip", "Release A", "EN", false),
            OnlineSubtitle("/subtitle/b.zip", "Release B", "EN", false),
        )
    val downloaded = mutableListOf<LocalSubtitle>()
    var writeFolder: SubtitleWriteFolder? = null

    var apiKey = initialKey
        private set

    override val apiKeyConfigured = MutableStateFlow(initialKey.isNotBlank())

    override suspend fun hasApiKey() = apiKeyConfigured.value

    override suspend fun setApiKey(value: String) {
        apiKey = value
        apiKeyConfigured.value = value.isNotBlank()
    }

    override suspend fun search(target: PlaybackTarget, query: String, language: String) = results

    override suspend fun saved(target: PlaybackTarget) = downloaded.toList()

    override suspend fun folderRequiringWriteAccess(target: PlaybackTarget) = writeFolder

    override suspend fun grantWriteAccess(target: PlaybackTarget, chosenTree: String) {
        if (writeFolder?.uri != chosenTree) throw SubtitleException(SubtitleError.FOLDER_SELECTION)
        writeFolder = null
    }

    override suspend fun download(target: PlaybackTarget, result: OnlineSubtitle): LocalSubtitle =
        LocalSubtitle("content://fixture${result.path}", result.release).also { downloaded += it }
}

private class TrackPreferencesFake : TrackPreferenceRepository {
    var writeGate: CompletableDeferred<Unit>? = null
    val saved = mutableMapOf<Long, TrackPreference>()

    override suspend fun get(mediaId: Long) = saved[mediaId]

    override suspend fun save(mediaId: Long, preference: TrackPreference) {
        writeGate?.await()
        saved[mediaId] = preference
    }
}
