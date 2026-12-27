package com.singam.lionlibrary.data.remote

import assertk.assertThat
import assertk.assertions.*
import com.singam.lionlibrary.data.mapper.toProviderMs
import com.singam.lionlibrary.data.mapper.toSkipDbSeconds
import com.singam.lionlibrary.data.mapper.toSkipSegments
import com.singam.lionlibrary.data.remote.dto.*
import com.singam.lionlibrary.domain.model.PlaybackChapter
import com.singam.lionlibrary.domain.model.SkipSegment
import com.singam.lionlibrary.domain.model.SkipSegmentPolicy
import com.singam.lionlibrary.domain.model.SkipSegmentType.CREDITS
import com.singam.lionlibrary.domain.model.SkipSegmentType.INTRO
import com.singam.lionlibrary.domain.model.SkipSegmentType.RECAP
import com.singam.lionlibrary.domain.model.SkipSource
import org.junit.jupiter.api.Test

/**
 * Break vectors: ms/s unit confusion and rounding at the half second, NaN/infinite/negative/huge
 * provider numbers, a present but unusable start that must not become "from the beginning", the
 * release duration missing or off by more than two seconds, SkipDB `outro` naming, shifted or
 * adjusted SkipDB matches, SkipDB "exact" answers for a release seconds longer or shorter, and
 * recaps from both providers.
 */
class SkipSegmentMappersTest {
    private val hour = 3_600_000L

    @Test
    fun `durations go to SkipDB in rounded whole seconds`() {
        assertThat(1_499L.toSkipDbSeconds()).isEqualTo(1L)
        assertThat(1_500L.toSkipDbSeconds()).isEqualTo(2L)
        assertThat(hour.toSkipDbSeconds()).isEqualTo(3_600L)
    }

    @Test
    fun `provider milliseconds reject non-finite, negative and absurd numbers`() {
        assertThat(1_234.9.toProviderMs()).isEqualTo(1_234L)
        assertThat(Double.NaN.toProviderMs()).isNull()
        assertThat(Double.POSITIVE_INFINITY.toProviderMs()).isNull()
        assertThat((-1.0).toProviderMs()).isNull()
        assertThat(1e300.toProviderMs()).isNull()
        assertThat((null as Double?).toProviderMs()).isNull()
    }

    @Test
    fun `TheIntroDB segments for the matching release are validated and kept`() {
        val dto =
            TheIntroDbMediaDto(
                groupDurationMs = hour + 1_500.0,
                intro = listOf(TheIntroDbSegmentDto(null, 23_000.0, 0.87, 12)),
                credits = listOf(TheIntroDbSegmentDto(hour - 100_000.0, null, 0.6, 3)),
            )
        assertThat(dto.toSkipSegments(hour))
            .containsExactly(
                SkipSegment(INTRO, 0, 23_000, SkipSource.THEINTRODB, 0.87),
                SkipSegment(CREDITS, hour - 100_000, null, SkipSource.THEINTRODB, 0.6),
            )
    }

    @Test
    fun `a different release is marked for alignment, beyond two minutes or unknown it is dropped`() {
        val segments = listOf(TheIntroDbSegmentDto(null, 23_000.0, 0.9, 5))
        assertThat(TheIntroDbMediaDto(hour + 2_001.0, segments).toSkipSegments(hour))
            .containsExactly(
                SkipSegment(INTRO, 0, 23_000, SkipSource.THEINTRODB, 0.9, hour + 2_001)
            )
        assertThat(TheIntroDbMediaDto(hour - 120_000.0, segments).toSkipSegments(hour))
            .containsExactly(
                SkipSegment(INTRO, 0, 23_000, SkipSource.THEINTRODB, 0.9, hour - 120_000)
            )
        assertThat(TheIntroDbMediaDto(hour + 120_001.0, segments).toSkipSegments(hour)).isEmpty()
        assertThat(TheIntroDbMediaDto(null, segments).toSkipSegments(hour)).isEmpty()
        assertThat(TheIntroDbMediaDto(0.0, segments).toSkipSegments(0)).isEmpty()
    }

    @Test
    fun `TheIntroDB confidence and release boundaries apply to live mapping`() {
        val candidates =
            listOf(0.4999, Double.NaN, Double.POSITIVE_INFINITY, null, 0.5).map {
                TheIntroDbSegmentDto(null, 23_000.0, it)
            }
        val expected = SkipSegment(INTRO, 0, 23_000, SkipSource.THEINTRODB, 0.5)
        assertThat(TheIntroDbMediaDto(hour + 2_000.0, candidates).toSkipSegments(hour))
            .containsExactly(expected)
        val approximate =
            TheIntroDbMediaDto(hour - 2_001.0, candidates).toSkipSegments(hour).single()
        assertThat(approximate).isEqualTo(expected.copy(referenceDurationMs = hour - 2_001))
        assertThat(SkipSegmentPolicy.resolveOnline(approximate, emptyList(), hour))
            .isEqualTo(expected.copy(isApproximate = true))
    }

    @Test
    fun `a present but unusable intro start is not read as the beginning`() {
        val dto =
            TheIntroDbMediaDto(
                hour.toDouble(),
                intro = listOf(TheIntroDbSegmentDto(Double.NaN, 23_000.0, 0.9, 5)),
            )
        assertThat(dto.toSkipSegments(hour)).isEmpty()
    }

    private fun skipDb(
        match: String = "exact",
        adjusted: Boolean? = false,
        confidence: Double = 0.6,
        offsetMs: Double? = 0.0,
    ) = SkipDbSegmentDto(hour - 120_000.0, hour - 10_000.0, match, adjusted, offsetMs, confidence)

    @Test
    fun `SkipDB outro maps to credits`() {
        val dto = SkipDbResponseDto(SkipDbSegmentsDto(outro = skipDb()))
        assertThat(dto.toSkipSegments(hour))
            .containsExactly(
                SkipSegment(CREDITS, hour - 120_000, hour - 10_000, SkipSource.SKIPDB, 0.6)
            )
    }

    @Test
    fun `SkipDB shifted, adjusted or weak matches are ignored`() {
        listOf(
                skipDb(match = "shifted"),
                skipDb(adjusted = true),
                skipDb(confidence = 0.4),
                skipDb(offsetMs = null),
                skipDb(offsetMs = 120_001.0),
            )
            .forEach { outro ->
                assertThat(SkipDbResponseDto(SkipDbSegmentsDto(outro = outro)).toSkipSegments(hour))
                    .isEmpty()
            }
    }

    @Test
    fun `a SkipDB offset marks the times against its reference release`() {
        // offset_ms is the requested duration minus the reference release's.
        val dto = SkipDbResponseDto(SkipDbSegmentsDto(outro = skipDb(offsetMs = 7_000.0)))
        assertThat(dto.toSkipSegments(hour))
            .containsExactly(
                SkipSegment(
                    CREDITS,
                    hour - 120_000,
                    hour - 10_000,
                    SkipSource.SKIPDB,
                    0.6,
                    referenceDurationMs = hour - 7_000,
                )
            )
        // Times past the end of the shorter reference release are rejected.
        val tooLate = SkipDbResponseDto(SkipDbSegmentsDto(outro = skipDb(offsetMs = 15_000.0)))
        assertThat(tooLate.toSkipSegments(hour)).isEmpty()
    }

    @Test
    fun `Young Sheldon S05E09 answers from a release 12 s shorter land on the file's chapters`() {
        val fileMs = 1_132_352L
        val chapters =
            listOf(0L, 34_701, 131_757, 431_640, 732_357, 1_037_662, 1_104_312, 1_132_298)
                .mapIndexed { index, start ->
                    PlaybackChapter(start, null, "Chapter 0${index + 1}")
                }
        val theIntroDb =
            TheIntroDbMediaDto(
                groupDurationMs = 1_120_000.0,
                intro = listOf(TheIntroDbSegmentDto(112_589.0, 128_990.0, 0.85, 6)),
                recap = listOf(TheIntroDbSegmentDto(1_000.0, 32_000.0, 0.6, 1)),
                credits = listOf(TheIntroDbSegmentDto(1_093_000.0, null, 0.6, 1)),
            )
        assertThat(
                theIntroDb.toSkipSegments(fileMs).mapNotNull {
                    SkipSegmentPolicy.alignToChapters(it, chapters, fileMs)
                }
            )
            .containsExactly(
                SkipSegment(RECAP, 1_000, 34_701, SkipSource.THEINTRODB, 0.6),
                SkipSegment(INTRO, 112_589, 131_757, SkipSource.THEINTRODB, 0.85),
                SkipSegment(CREDITS, 1_104_312, null, SkipSource.THEINTRODB, 0.6),
            )
    }

    @Test
    fun `recaps from both providers are kept`() {
        val theIntroDb =
            TheIntroDbMediaDto(
                groupDurationMs = hour.toDouble(),
                recap = listOf(TheIntroDbSegmentDto(0.0, 26_000.0, 0.6, 1)),
            )
        assertThat(theIntroDb.toSkipSegments(hour))
            .containsExactly(SkipSegment(RECAP, 0, 26_000, SkipSource.THEINTRODB, 0.6))
        val skipDb =
            SkipDbResponseDto(
                SkipDbSegmentsDto(recap = SkipDbSegmentDto(0.0, 21_900.0, "exact", false, 0.0, 0.9))
            )
        assertThat(skipDb.toSkipSegments(hour))
            .containsExactly(SkipSegment(RECAP, 0, 21_900, SkipSource.SKIPDB, 0.9))
    }

    @Test
    fun `SkipDB with no segments object yields nothing`() {
        assertThat(SkipDbResponseDto(null).toSkipSegments(hour)).isEmpty()
    }
}
