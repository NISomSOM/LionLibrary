package com.singam.lionlibrary.domain

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.*
import com.singam.lionlibrary.domain.model.*
import com.singam.lionlibrary.domain.model.SkipSegmentType.CREDITS
import com.singam.lionlibrary.domain.model.SkipSegmentType.INTRO
import com.singam.lionlibrary.domain.model.SkipSegmentType.RECAP
import com.singam.lionlibrary.domain.repository.SkipSegmentRepository
import com.singam.lionlibrary.domain.usecase.SkipSegmentSession
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.jupiter.api.Test

/**
 * Break vectors: a lookup before any duration, chapters that already cover one or both types, the
 * switch off at start, turned off mid-flight and back on, a slow answer arriving after the file
 * changed, provider failure, and duration changes at, below and above the tolerance (repeatedly).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SkipSegmentSessionTest {
    private val key = SkipLookupKey(1396, false, 1, 1)
    private val hour = 3_600_000L
    private val onlineIntro = SkipSegment(INTRO, 0, 90_000, SkipSource.THEINTRODB, 0.9)
    private val onlineCredits = SkipSegment(CREDITS, hour - 120_000, null, SkipSource.SKIPDB, 0.8)

    private class Request(
        val durationMs: Long,
        val types: Set<SkipSegmentType>,
        val answer: CompletableDeferred<OperationResult<List<SkipSegment>, DataError>>,
    )

    private class FakeRepository(val finishAfterCancellation: Boolean = false) :
        SkipSegmentRepository {
        val requests = mutableListOf<Request>()
        var cancelled = 0
        var lateReturns = 0

        override suspend fun onlineSegments(
            key: SkipLookupKey,
            durationMs: Long,
            types: Set<SkipSegmentType>,
            chapters: () -> List<PlaybackChapter>,
        ): OperationResult<List<SkipSegment>, DataError> {
            val request = Request(durationMs, types, CompletableDeferred())
            requests += request
            try {
                return request.answer.await()
            } catch (e: kotlinx.coroutines.CancellationException) {
                cancelled++
                if (!finishAfterCancellation) throw e
                return withContext(NonCancellable) { request.answer.await() }.also { lateReturns++ }
            }
        }
    }

    private fun TestScope.session(repository: FakeRepository, online: Boolean = true) =
        SkipSegmentSession(repository, backgroundScope).apply { setOnlineEnabled(online) }

    @Test
    fun `no lookup starts until a positive duration is known`() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = FakeRepository()
            val session = session(repository)
            session.start(key)
            session.onPlayback(0, emptyList())
            session.onPlayback(-1, emptyList())
            assertThat(repository.requests).isEmpty()
            session.onPlayback(hour, emptyList())
            assertThat(repository.requests.single().types).isEqualTo(setOf(RECAP, INTRO, CREDITS))
        }

    @Test
    fun `an online answer is published, and a repeated duration does not ask again`() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = FakeRepository()
            val session = session(repository)
            session.segments.test {
                assertThat(awaitItem()).isEmpty()
                session.start(key)
                session.onPlayback(hour, emptyList())
                repository.requests
                    .single()
                    .answer
                    .complete(OperationResult.Success(listOf(onlineIntro)))
                assertThat(awaitItem()).containsExactly(onlineIntro)
                session.onPlayback(hour, emptyList())
                assertThat(repository.requests).hasSize(1)
            }
        }

    @Test
    fun `types already named by chapters are not requested online`() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = FakeRepository()
            val session = session(repository)
            session.start(key)
            session.onPlayback(hour, listOf(PlaybackChapter(30_000, 120_000, "Opening")))
            assertThat(repository.requests.single().types).isEqualTo(setOf(RECAP, CREDITS))
        }

    @Test
    fun `local intro works offline and a named opening takes priority`() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = FakeRepository()
            val session = session(repository, online = false)
            val local = SkipSegment(INTRO, 42_000, 61_000, SkipSource.LOCAL_THEME)
            session.start(key) { local }
            session.onPlayback(hour, emptyList())
            assertThat(session.segments.value).containsExactly(local)
            session.onPlayback(hour, listOf(PlaybackChapter(40_000, 59_000, "Opening")))
            assertThat(session.segments.value.single().source).isEqualTo(SkipSource.CHAPTER)
            session.start(key.copy(episode = 2))
            session.onPlayback(hour, emptyList())
            assertThat(session.segments.value).isEmpty()
            assertThat(repository.requests).isEmpty()
        }

    @Test
    fun `chapters for every type need no online request at all`() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = FakeRepository()
            val session = session(repository)
            session.start(key)
            session.onPlayback(
                hour,
                listOf(
                    PlaybackChapter(0, 25_000, "Recap"),
                    PlaybackChapter(30_000, 120_000, "OP"),
                    PlaybackChapter(hour - 90_000, null, "ED"),
                ),
            )
            assertThat(repository.requests).isEmpty()
            assertThat(session.segments.value.map { it.source }).containsOnly(SkipSource.CHAPTER)
        }

    @Test
    fun `files without an online identity use chapters only`() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = FakeRepository()
            val session = session(repository)
            session.start(null)
            session.onPlayback(hour, listOf(PlaybackChapter(30_000, 120_000, "Intro")))
            assertThat(repository.requests).isEmpty()
            assertThat(session.segments.value).hasSize(1)
        }

    @Test
    fun `with the switch off nothing is requested, and turning it on starts the lookup`() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = FakeRepository()
            val session = session(repository, online = false)
            session.start(key)
            session.onPlayback(hour, emptyList())
            assertThat(repository.requests).isEmpty()
            session.setOnlineEnabled(true)
            assertThat(repository.requests).hasSize(1)
        }

    @Test
    fun `turning the switch off cancels the lookup in flight and removes online buttons`() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = FakeRepository()
            val session = session(repository)
            session.start(key)
            session.onPlayback(hour, listOf(PlaybackChapter(30_000, 120_000, "OP")))
            session.setOnlineEnabled(false)
            assertThat(repository.cancelled).isEqualTo(1)
            assertThat(session.segments.value.map { it.source }).containsOnly(SkipSource.CHAPTER)

            session.setOnlineEnabled(true)
            repository.requests
                .last()
                .answer
                .complete(OperationResult.Success(listOf(onlineCredits)))
            assertThat(session.segments.value).contains(onlineCredits)
            session.setOnlineEnabled(false)
            assertThat(session.segments.value).doesNotContain(onlineCredits)
        }

    @Test
    fun `a late answer for the previous file is discarded`() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = FakeRepository(finishAfterCancellation = true)
            val session = session(repository)
            session.start(key)
            session.onPlayback(hour, emptyList())
            val stale = repository.requests.single().answer
            session.start(key.copy(episode = 2))
            session.onPlayback(hour, emptyList())
            repository.requests
                .last()
                .answer
                .complete(OperationResult.Success(listOf(onlineCredits)))

            stale.complete(OperationResult.Success(listOf(onlineIntro)))

            assertThat(repository.cancelled).isEqualTo(1)
            assertThat(repository.lateReturns).isEqualTo(1)
            assertThat(session.segments.value).containsExactly(onlineCredits)
        }

    @Test
    fun `an intro without chapter edges is offered manually and improves when chapters arrive`() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = FakeRepository()
            val session = session(repository)
            session.start(key)
            session.onPlayback(hour, emptyList())
            val timedElsewhere =
                onlineIntro.copy(endMs = 88_000, referenceDurationMs = hour - 10_000)
            repository.requests
                .single()
                .answer
                .complete(OperationResult.Success(listOf(timedElsewhere)))
            assertThat(session.segments.value)
                .containsExactly(onlineIntro.copy(endMs = 88_000, isApproximate = true))
            val chapters =
                listOf(
                    PlaybackChapter(0, null, "Chapter 01"),
                    PlaybackChapter(91_500, null, "Chapter 02"),
                )
            session.onPlayback(hour, chapters)
            assertThat(session.segments.value)
                .containsExactly(onlineIntro.copy(endMs = 91_500, isApproximate = true))
        }

    @Test
    fun `a failed lookup leaves chapter buttons in place`() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = FakeRepository()
            val session = session(repository)
            session.start(key)
            session.onPlayback(hour, listOf(PlaybackChapter(30_000, 120_000, "OP")))
            repository.requests.single().answer.complete(OperationResult.Failure(DataError.OFFLINE))
            assertThat(session.segments.value).hasSize(1)
        }

    @Test
    fun `a duration change beyond two seconds revalidates exactly once`() =
        runTest(UnconfinedTestDispatcher()) {
            val repository = FakeRepository()
            val session = session(repository)
            session.start(key)
            session.onPlayback(hour, emptyList())
            repository.requests
                .single()
                .answer
                .complete(OperationResult.Success(listOf(onlineIntro)))
            session.onPlayback(hour + 2_000, emptyList())
            assertThat(repository.requests).hasSize(1)
            session.onPlayback(hour + 60_000, emptyList())
            assertThat(repository.requests).hasSize(2)
            assertThat(repository.requests.last().durationMs).isEqualTo(hour + 60_000)
            // The old answer belonged to the old duration.
            assertThat(session.segments.value).isEmpty()
            session.onPlayback(hour + 600_000, emptyList())
            assertThat(repository.requests).hasSize(2)
        }
}
