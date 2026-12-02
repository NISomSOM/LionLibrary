package com.singam.lionlibrary.domain.model

/** Search hint. Its boundaries are checked against recurring audio before saving a skip. */
data class IntroHint(val startMs: Long, val endMs: Long)

data class IntroTheme(
    val durationSamples: Int,
    val firstOffset: Int,
    val first: ShortArray,
    val lastOffset: Int,
    val last: ShortArray,
)
