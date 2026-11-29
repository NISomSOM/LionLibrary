package com.singam.lionlibrary.data.mapper

import com.singam.lionlibrary.data.remote.dto.SkipDbResponseDto
import com.singam.lionlibrary.data.remote.dto.SkipDbSegmentDto
import com.singam.lionlibrary.data.remote.dto.TheIntroDbMediaDto
import com.singam.lionlibrary.data.remote.dto.TheIntroDbSegmentDto
import com.singam.lionlibrary.domain.model.SkipSegment
import com.singam.lionlibrary.domain.model.SkipSegmentPolicy
import com.singam.lionlibrary.domain.model.SkipSegmentType
import com.singam.lionlibrary.domain.model.SkipSource
import kotlin.math.abs
import kotlin.math.roundToLong

// Ten trillion ms (~317 years) rejects absurd or overflowing provider numbers before Long math.
private const val MaximumProviderMs = 10_000_000_000_000.0

/** A provider millisecond value as a Long, or null when absent, fractional garbage or absurd. */
internal fun Double?.toProviderMs(): Long? =
    this?.takeIf { it.isFinite() && it >= 0 && it <= MaximumProviderMs }?.toLong()

/** SkipDB matches on whole seconds; round to the nearest one. */
internal fun Long.toSkipDbSeconds(): Long = (this + 500) / 1_000

/**
 * Validates one provider interval. When the provider's reference release is [referenceMs] long and
 * differs from the file beyond the tolerance, it is validated against that release and marked for
 * [SkipSegmentPolicy.alignToChapters]; a gap beyond [SkipSegmentPolicy.MAX_REFERENCE_GAP_MS] drops
 * it.
 */
private fun referenced(
    type: SkipSegmentType,
    startMs: Double?,
    endMs: Double?,
    referenceMs: Long,
    fileDurationMs: Long,
    source: SkipSource,
    confidence: Double?,
): SkipSegment? {
    // A present-but-unusable start must not be read as "from the beginning".
    if (startMs != null && startMs.toProviderMs() == null) return null
    if (endMs != null && endMs.toProviderMs() == null) return null
    if (fileDurationMs <= 0 || referenceMs <= 0) return null
    val gap = abs(referenceMs - fileDurationMs)
    if (gap > SkipSegmentPolicy.MAX_REFERENCE_GAP_MS) return null
    val matching = gap <= SkipSegmentPolicy.DURATION_TOLERANCE_MS
    val segment =
        SkipSegmentPolicy.validateOnline(
            type,
            startMs.toProviderMs(),
            endMs.toProviderMs(),
            if (matching) fileDurationMs else referenceMs,
            source,
            confidence,
        )
    return if (matching) segment else segment?.copy(referenceDurationMs = referenceMs)
}

/**
 * Eligible, validated TheIntroDB segments; previews are ignored. Times from a release of another
 * length (up to [SkipSegmentPolicy.MAX_REFERENCE_GAP_MS]) carry that length for chapter alignment.
 */
fun TheIntroDbMediaDto.toSkipSegments(fileDurationMs: Long): List<SkipSegment> {
    val groupDuration = groupDurationMs?.toProviderMs()
    fun List<TheIntroDbSegmentDto>?.valid(type: SkipSegmentType) =
        orEmpty().mapNotNull { dto ->
            if (dto.confidence == null || dto.confidence < SkipSegmentPolicy.MIN_CONFIDENCE)
                return@mapNotNull null
            referenced(
                type,
                dto.startMs,
                dto.endMs,
                groupDuration ?: return@mapNotNull null,
                fileDurationMs,
                SkipSource.THEINTRODB,
                dto.confidence,
            )
        }
    return recap.valid(SkipSegmentType.RECAP) +
        intro.valid(SkipSegmentType.INTRO) +
        credits.valid(SkipSegmentType.CREDITS)
}

/**
 * Eligible, validated SkipDB segments; `outro` maps to credits, previews are ignored. SkipDB's
 * `offset_ms` is the requested duration minus its reference release's, so an offset beyond the
 * tolerance marks the times for chapter alignment against that release.
 */
fun SkipDbResponseDto.toSkipSegments(fileDurationMs: Long): List<SkipSegment> {
    fun SkipDbSegmentDto?.valid(type: SkipSegmentType): SkipSegment? {
        val dto = this ?: return null
        if (
            !SkipSegmentPolicy.isSkipDbEligible(
                dto.confidence,
                dto.match,
                dto.adjusted,
                dto.offsetMs,
            )
        )
            return null
        val offset = dto.offsetMs ?: return null
        if (abs(offset) > SkipSegmentPolicy.MAX_REFERENCE_GAP_MS) return null
        return referenced(
            type,
            dto.startMs,
            dto.endMs,
            fileDurationMs - offset.roundToLong(),
            fileDurationMs,
            SkipSource.SKIPDB,
            dto.confidence,
        )
    }
    return listOfNotNull(
        segments?.recap.valid(SkipSegmentType.RECAP),
        segments?.intro.valid(SkipSegmentType.INTRO),
        segments?.outro.valid(SkipSegmentType.CREDITS),
    )
}
