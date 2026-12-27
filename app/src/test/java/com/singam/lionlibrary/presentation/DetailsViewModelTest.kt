package com.singam.lionlibrary.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.*
import com.singam.lionlibrary.R
import com.singam.lionlibrary.domain.model.CastMember
import com.singam.lionlibrary.domain.model.MediaType
import com.singam.lionlibrary.domain.model.Season
import com.singam.lionlibrary.domain.model.TitleCredits
import com.singam.lionlibrary.domain.repository.MediaRepository
import com.singam.lionlibrary.domain.repository.WatchProgressRepository
import com.singam.lionlibrary.presentation.common.UiText
import com.singam.lionlibrary.presentation.details.DetailsAction
import com.singam.lionlibrary.presentation.details.DetailsEvent
import com.singam.lionlibrary.presentation.details.DetailsViewModel
import com.singam.lionlibrary.presentation.player.ExternalPlaybackRouter
import com.singam.lionlibrary.testing.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.*
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * Break vectors: Room collected while the player covers Details, a loading state (and so a replayed
 * loaded fade) after returning, a watchlist toggle that is not reflected or needs a re-read, rows
 * removed while open, an id of 0 from a broken route, a restored season that no longer exists,
 * Letterboxd fetched again on every return or for shows, playing a movie with no file, and watched
 * toggles/"up to here" writing the wrong episode ids.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DetailsViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val media = FakeMediaRepository()
    private val history = FakeWatchProgressRepository()
    private val settings = FakeSettingsRepository()
    private val metadata = FakeTitleMetadataRefresh()

    @BeforeEach fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterEach fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(
        id: Long,
        handle: SavedStateHandle = SavedStateHandle(mapOf("mediaId" to id)),
        media: MediaRepository = this.media,
        history: WatchProgressRepository = this.history,
    ) =
        DetailsViewModel(
            handle,
            media,
            history,
            UnusedLaunchPlayer(),
            ExternalPlaybackRouter(settings, media, history, UnusedLaunchPlayer()),
            FakeDeletionRepository(),
            metadata,
        )

    private fun show(id: Long = 3) {
        media.put(media(id, MediaType.TV_SHOW))
        media.seasons.value =
            mapOf(id to listOf(Season(1, id, 1, "S1", null), Season(2, id, 2, "S2", null)))
        media.episodes.value =
            mapOf(
                id to
                    listOf(
                        episode(31, id, 1, 1, end = 2),
                        episode(33, id, 1, 3),
                        episode(41, id, 2, 1),
                    )
            )
    }

    @Test
    fun `new metadata updates arrive through the same observed title row`() =
        runTest(dispatcher) {
            val movie = media(7, tmdbId = 45)
            media.put(movie)
            val vm = viewModel(7)
            backgroundScope.launch { vm.state.collect {} }
            assertThat(vm.state.value.media?.id).isEqualTo(7L)
            assertThat(vm.state.value.credits).isNull()
            val expected = TitleCredits(listOf("Director"), listOf(CastMember("Actor", "Role")))
            media.put(movie.copy(titleCredits = expected, letterboxdRating = 4f))
            assertThat(vm.state.value.credits).isEqualTo(expected)
            media.put(movie.copy(isWatchlisted = true, titleCredits = expected))
            assertThat(vm.state.value.credits).isEqualTo(expected)
            assertThat(metadata.requested).containsExactly(listOf(7L))
            vm.viewModelScope.cancel()
        }

    @Test
    fun `the first loaded frame includes saved credits and Letterboxd rating`() =
        runTest(dispatcher) {
            val expected = TitleCredits(listOf("Director"), emptyList())
            media.put(media(7).copy(titleCredits = expected, letterboxdRating = 4f))
            val vm = viewModel(7)
            vm.state.test {
                var frame = awaitItem()
                while (frame.isLoading) frame = awaitItem()
                assertThat(frame.credits).isEqualTo(expected)
                assertThat(frame.media?.letterboxdRating).isEqualTo(4f)
            }
            vm.viewModelScope.cancel()
        }

    @Test
    fun `nothing is observed until collected and observation stops after the grace period`() =
        runTest(dispatcher) {
            media.put(media(7))
            val vm = viewModel(7)
            assertThat(media.subscriptions.active.value).isEqualTo(0)

            val collector = backgroundScope.launch { vm.state.collect {} }
            assertThat(vm.state.value.media?.id).isEqualTo(7L)
            collector.cancel()
            advanceTimeBy(5_001)

            assertThat(media.subscriptions.active.value).isEqualTo(0)
            assertThat(history.subscriptions.active.value).isEqualTo(0)
            vm.viewModelScope.cancel()
        }

    @Test
    fun `returning from playback shows cached content first, then fresh progress`() =
        runTest(dispatcher) {
            media.put(media(7))
            val vm = viewModel(7)
            val first = backgroundScope.launch { vm.state.collect {} }
            first.cancel()
            advanceTimeBy(10_000)
            history.seed(7, 0, positionMs = 65_000)

            vm.state.test {
                val cached = awaitItem()
                assertThat(cached.isLoading).isFalse()
                assertThat(cached.media?.id).isEqualTo(7L)
                cancelAndIgnoreRemainingEvents()
            }
            // StateFlow may conflate the cached and fresh values; the fresh one must win.
            backgroundScope.launch { vm.state.collect {} }
            assertThat(vm.state.value.moviePositionMs).isEqualTo(65_000L)
            vm.viewModelScope.cancel()
        }

    @Test
    fun `watchlist toggle arrives through the observed row`() =
        runTest(dispatcher) {
            media.put(media(7))
            val vm = viewModel(7)
            backgroundScope.launch { vm.state.collect {} }

            vm.onAction(DetailsAction.ToggleWatchlist)

            assertThat(media.toggled).containsExactly(7L)
            assertThat(vm.state.value.media?.isWatchlisted).isEqualTo(true)
            assertThat(vm.state.value.isLoading).isFalse()
            vm.viewModelScope.cancel()
        }

    @Test
    fun `failed watchlist writes show an error and leave the observed row unchanged`() =
        runTest(dispatcher) {
            media.put(media(7))
            val broken =
                object : MediaRepository by media {
                    override suspend fun toggleWatchlist(id: Long) = error("disk full")
                }
            val vm = viewModel(7, media = broken)
            backgroundScope.launch { vm.state.collect {} }
            vm.events.test {
                vm.onAction(DetailsAction.ToggleWatchlist)
                assertThat(awaitItem())
                    .isEqualTo(DetailsEvent.ShowError(UiText.Resource(R.string.error_storage)))
            }
            assertThat(vm.state.value.media?.isWatchlisted).isEqualTo(false)
            vm.viewModelScope.cancel()
        }

    @Test
    fun `failed start writes still play the selected episode while cancellation stops navigation`() =
        runTest(dispatcher) {
            show()
            val broken =
                object : WatchProgressRepository by history {
                    override suspend fun markAsStarted(mediaId: Long, episodeId: Long) {
                        if (episodeId == 31L) throw CancellationException()
                        error("disk full")
                    }
                }
            val vm = viewModel(3, history = broken)
            backgroundScope.launch { vm.state.collect {} }
            vm.events.test {
                vm.onAction(DetailsAction.OnPlayEpisode(31))
                runCurrent()
                expectNoEvents()
                vm.onAction(DetailsAction.OnPlayEpisode(33))
                assertThat(awaitItem())
                    .isEqualTo(DetailsEvent.ShowError(UiText.Resource(R.string.error_storage)))
                assertThat(awaitItem())
                    .isEqualTo(DetailsEvent.NavigateToPlayer(MediaType.TV_SHOW, 33))
            }
            vm.viewModelScope.cancel()
        }

    @Test
    fun `history written elsewhere updates watched state live`() =
        runTest(dispatcher) {
            media.put(media(7))
            val vm = viewModel(7)
            backgroundScope.launch { vm.state.collect {} }
            assertThat(vm.state.value.isMovieWatched).isFalse()

            history.seed(7, 0, positionMs = 0, completed = true)

            assertThat(vm.state.value.isMovieWatched).isTrue()
            vm.viewModelScope.cancel()
        }

    @Test
    fun `row removed while open shows the missing-file error`() =
        runTest(dispatcher) {
            media.put(media(7))
            val vm = viewModel(7)
            backgroundScope.launch { vm.state.collect {} }

            media.items.update { it - 7L }

            assertThat(vm.state.value.media).isNull()
            assertThat(vm.state.value.error).isEqualTo(UiText.Resource(R.string.file_access_error))
            vm.viewModelScope.cancel()
        }

    @Test
    fun `zero id from a broken route is an error, not an endless spinner`() =
        runTest(dispatcher) {
            val vm = viewModel(0)
            backgroundScope.launch { vm.state.collect {} }

            assertThat(vm.state.value.isLoading).isFalse()
            assertThat(vm.state.value.error).isEqualTo(UiText.Resource(R.string.file_access_error))
            assertThat(metadata.requested).isEmpty()
            vm.viewModelScope.cancel()
        }

    @Test
    fun `restored season that no longer exists falls back to the first season`() =
        runTest(dispatcher) {
            show()
            val vm =
                viewModel(3, SavedStateHandle(mapOf<String, Any>("mediaId" to 3L, "season" to 9)))
            backgroundScope.launch { vm.state.collect {} }

            assertThat(vm.state.value.selectedSeasonNumber).isEqualTo(1)
            assertThat(vm.state.value.episodes.map { it.id }).containsExactly(31L, 33L)
            vm.viewModelScope.cancel()
        }

    @Test
    fun `season choice is saved and switches the episode list`() =
        runTest(dispatcher) {
            show()
            val handle = SavedStateHandle(mapOf("mediaId" to 3L))
            val handleVm = viewModel(3, handle)
            backgroundScope.launch { handleVm.state.collect {} }

            handleVm.onAction(DetailsAction.OnSeasonSelected(2))

            assertThat(handleVm.state.value.selectedSeasonNumber).isEqualTo(2)
            assertThat(handleVm.state.value.episodes.map { it.id }).containsExactly(41L)
            handleVm.viewModelScope.cancel()

            val restored = viewModel(3, handle)
            backgroundScope.launch { restored.state.collect {} }
            assertThat(restored.state.value.selectedSeasonNumber).isEqualTo(2)
            assertThat(restored.state.value.episodes.map { it.id }).containsExactly(41L)
            restored.viewModelScope.cancel()
        }

    @Test
    fun `Details prioritizes each opened title once across screen re-observation`() =
        runTest(dispatcher) {
            media.put(media(7))
            show()
            val movie = viewModel(7)
            val collector = backgroundScope.launch { movie.state.collect {} }
            collector.cancel()
            advanceTimeBy(10_000)
            backgroundScope.launch { movie.state.collect {} }
            val series = viewModel(3)

            assertThat(metadata.requested).containsExactly(listOf(7L), listOf(3L))
            movie.viewModelScope.cancel()
            series.viewModelScope.cancel()
        }

    @Test
    fun `play movie marks it started before navigating, and a missing file is an error`() =
        runTest(dispatcher) {
            media.put(media(7), media(8, filePath = null))
            val playable = viewModel(7)
            backgroundScope.launch { playable.state.collect {} }
            playable.events.test {
                playable.onAction(DetailsAction.OnPlayMovie)
                assertThat(awaitItem()).isEqualTo(DetailsEvent.NavigateToPlayer(MediaType.MOVIE, 7))
            }
            assertThat(history.calls).containsExactly("started:7:0")

            val missing = viewModel(8)
            backgroundScope.launch { missing.state.collect {} }
            missing.events.test {
                missing.onAction(DetailsAction.OnPlayMovie)
                assertThat(awaitItem())
                    .isEqualTo(DetailsEvent.ShowError(UiText.Resource(R.string.file_access_error)))
            }
            playable.viewModelScope.cancel()
            missing.viewModelScope.cancel()
        }

    @Test
    fun `episode watched toggle flips the exact episode both ways`() =
        runTest(dispatcher) {
            show()
            val vm = viewModel(3)
            backgroundScope.launch { vm.state.collect {} }

            vm.onAction(DetailsAction.OnMarkEpisodeWatchedToggle(33))
            assertThat(vm.state.value.watchedEpisodeIds).containsOnly(33L)
            vm.onAction(DetailsAction.OnMarkEpisodeWatchedToggle(33))

            assertThat(history.calls).containsExactly("watched:3:33", "unwatched:3:33")
            assertThat(vm.state.value.watchedEpisodeIds).isEmpty()
            vm.viewModelScope.cancel()
        }

    @Test
    fun `watched up to includes the combined first file and earlier seasons only`() =
        runTest(dispatcher) {
            show()
            val vm = viewModel(3)
            backgroundScope.launch { vm.state.collect {} }

            vm.onAction(DetailsAction.OnMarkWatchedUpTo(episode(33, 3, 1, 3)))

            assertThat(history.calls).containsExactly("watchedAll:3:31,33")
            vm.viewModelScope.cancel()
        }

    @Test
    fun `resume target follows history, next unwatched after a finished combined file`() =
        runTest(dispatcher) {
            show()
            history.seed(3, 31, positionMs = 0, completed = true)
            val vm = viewModel(3)
            backgroundScope.launch { vm.state.collect {} }

            assertThat(vm.state.value.nextEpisodeToWatch?.id).isEqualTo(33L)
            vm.viewModelScope.cancel()
        }

    @Test
    fun `related titles share a genre and never include the page's own title`() =
        runTest(dispatcher) {
            val own = media(7, genres = "Drama,Crime")
            media.put(own)
            media.browseAnswer = {
                listOf(own, media(8, genres = "Comedy"), media(9, genres = "crime"))
            }
            val vm = viewModel(7)
            backgroundScope.launch { vm.state.collect {} }

            assertThat(vm.state.value.relatedMedia.map { it.id }).containsExactly(9L)
            vm.viewModelScope.cancel()
        }

    @Test
    fun `a failing library query only leaves the related row empty`() =
        runTest(dispatcher) {
            media.put(media(7, genres = "Drama"))
            media.browseFailure = IllegalStateException("db")
            val vm = viewModel(7)
            backgroundScope.launch { vm.state.collect {} }

            assertThat(vm.state.value.media?.id).isEqualTo(7L)
            assertThat(vm.state.value.error).isNull()
            assertThat(vm.state.value.relatedMedia).isEmpty()
            vm.viewModelScope.cancel()
        }
}
