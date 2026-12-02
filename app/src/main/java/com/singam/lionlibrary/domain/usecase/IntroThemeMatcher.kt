package com.singam.lionlibrary.domain.usecase

import com.singam.lionlibrary.domain.model.IntroTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

private const val MIN_CORRELATION = .76
private const val MATCH_MARGIN = .09

/**
 * Normalized waveform comparison. Two separated anchors must agree on the same offset, so a
 * repeated motif or a shortened opening does not produce a skip to an unverified end.
 */
internal object IntroThemeMatcher {
    const val SAMPLE_RATE = 2_000
    private const val ANCHOR = SAMPLE_RATE * 3 / 2
    private const val HOP = SAMPLE_RATE / 8
    private const val OFFSET_TOLERANCE = SAMPLE_RATE / 25

    data class Range(val start: Int, val end: Int)

    fun template(audio: ShortArray, range: Range, interiorMarginMs: Int = 500): IntroTheme? {
        val length = range.end - range.start
        if (range.start < 0 || range.end > audio.size || length < SAMPLE_RATE * 5) return null
        val first = minOf(interiorMarginMs * SAMPLE_RATE / 1_000, (length - ANCHOR * 2) / 2)
        val last = length - ANCHOR - first
        return IntroTheme(
            length,
            first,
            audio.copyOfRange(range.start + first, range.start + first + ANCHOR),
            last,
            audio.copyOfRange(range.start + last, range.start + last + ANCHOR),
        )
    }

    fun find(theme: IntroTheme, audio: ShortArray): Range? {
        val first = locate(theme.first, audio) ?: return null
        val last = locate(theme.last, audio) ?: return null
        val start = first - theme.firstOffset
        if (abs(last - theme.lastOffset - start) > OFFSET_TOLERANCE) return null
        val end = start + theme.durationSamples
        if (start < 0 || end > audio.size) return null
        return Range(start, end)
    }

    /**
     * Confirm both transitions around the provider hint with two independent episodes. The common
     * run around both anchors supplies the boundaries instead of copying the hint's possibly
     * early/late end. Return no template if either transition is missing.
     */
    fun learn(seed: ShortArray, hint: Range, witnesses: List<ShortArray>): IntroTheme? {
        val interior =
            if (hint.end - hint.start >= 10 * SAMPLE_RATE)
                Range(hint.start + 2 * SAMPLE_RATE, hint.end - 2 * SAMPLE_RATE)
            else hint
        val candidate = template(seed, interior) ?: return null
        val offsets = witnesses.mapNotNull { audio ->
            find(candidate, audio)?.let { audio to it.start - interior.start }
        }
        if (offsets.size < 2) return null
        val runs = offsets.mapNotNull { (audio, offset) ->
            sameRun(seed, hint, audio, offset)
        }
        if (runs.size < 2) return null
        val start = runs.maxOf { it.start }
        val end = runs.minOf { it.end }
        // A difference of multiple frames can indicate separate edits with the same soundtrack.
        if (
            runs.maxOf { it.start } - runs.minOf { it.start } > HOP * 4 ||
                runs.maxOf { it.end } - runs.minOf { it.end } > HOP * 4
        )
            return null
        return template(seed, Range(start, end))
    }

    /**
     * Find a repeated sequence without a catalog hint. Require the same transitions in three
     * episodes, and decline to choose if two different recurring sequences qualify.
     */
    suspend fun discover(episodes: List<ShortArray>): IntroTheme? {
        if (episodes.size != 3) return null
        val seed = episodes[0]
        var opening: Range? = null
        val step = 5 * SAMPLE_RATE
        for (start in SAMPLE_RATE until seed.size - ANCHOR step step) {
            currentCoroutineContext().ensureActive()
            if (opening?.let { start in it.start until it.end } == true) continue
            val anchor = seed.copyOfRange(start, start + ANCHOR)
            val first = locate(anchor, episodes[1]) ?: continue
            val second = locate(anchor, episodes[2]) ?: continue
            val middle = start + ANCHOR / 2
            val a =
                sameRun(
                    seed,
                    middle,
                    episodes[1],
                    first - start,
                    120 * SAMPLE_RATE,
                    allowOrigin = true,
                ) ?: continue
            val b =
                sameRun(
                    seed,
                    middle,
                    episodes[2],
                    second - start,
                    120 * SAMPLE_RATE,
                    allowOrigin = true,
                ) ?: continue
            if (abs(a.start - b.start) > HOP * 4 || abs(a.end - b.end) > HOP * 4) continue
            val common = Range(maxOf(a.start, b.start), minOf(a.end, b.end))
            if (common.end - common.start !in (8 * SAMPLE_RATE)..(120 * SAMPLE_RATE)) continue
            val theme = template(seed, common) ?: continue
            if (episodes.drop(1).any { find(theme, it) == null }) continue
            if (opening != null) return null
            opening = common
        }
        return opening?.let { template(seed, it) }
    }

    private fun sameRun(seed: ShortArray, hint: Range, other: ShortArray, offset: Int): Range? {
        val middle = (hint.start + hint.end) / 2
        val run =
            sameRun(seed, middle, other, offset, hint.end - hint.start + 4 * SAMPLE_RATE)
                ?: return null
        return run.takeIf {
            abs(it.start - hint.start) <= 6 * SAMPLE_RATE &&
                abs(it.end - hint.end) <= 6 * SAMPLE_RATE
        }
    }

    private fun sameRun(
        seed: ShortArray,
        middle: Int,
        other: ShortArray,
        offset: Int,
        limit: Int,
        allowOrigin: Boolean = false,
    ): Range? {
        fun equal(at: Int): Boolean {
            val otherAt = at + offset
            if (at < 0 || at + HOP > seed.size || otherAt < 0 || otherAt + HOP > other.size)
                return false
            // Each comparison can tolerate the small offset error of a resampled audio track.
            return (-2..2).any { shift ->
                otherAt + shift >= 0 &&
                    otherAt + shift + HOP <= other.size &&
                    correlation(seed, at, other, otherAt + shift, HOP) >= .64
            }
        }

        if (!equal(middle)) return null
        fun boundary(step: Int): Int? {
            var at = middle
            var lastEqual = middle
            var misses = 0
            while (abs(at - middle) <= limit) {
                at += step
                if (allowOrigin && step < 0 && abs(offset) <= HOP && (at < 0 || at + offset < 0))
                    return 0
                if (
                    at < 0 ||
                        at + HOP > seed.size ||
                        at + offset < 0 ||
                        at + offset + HOP > other.size
                )
                    return null
                if (equal(at)) {
                    lastEqual = at
                    misses = 0
                } else if (++misses == 4) {
                    return lastEqual
                }
            }
            return null
        }
        val start = boundary(-HOP) ?: return null
        val end = (boundary(HOP) ?: return null) + HOP
        if (end == seed.size || end + offset == other.size) return null
        return Range(start, end)
    }

    private fun correlation(
        a: ShortArray,
        aStart: Int,
        b: ShortArray,
        bStart: Int,
        n: Int,
    ): Double {
        var dot = 0.0
        var aa = 0.0
        var bb = 0.0
        for (i in 0 until n) {
            val x = a[aStart + i].toDouble()
            val y = b[bStart + i].toDouble()
            dot += x * y
            aa += x * x
            bb += y * y
        }
        return if (aa * bb == 0.0) 0.0 else dot / sqrt(aa * bb)
    }

    private fun locate(anchor: ShortArray, audio: ShortArray): Int? {
        if (anchor.isEmpty() || anchor.size > audio.size) return null
        val size = Integer.highestOneBit(audio.size + anchor.size - 2) * 2
        val real = DoubleArray(size)
        val imag = DoubleArray(size)
        val kernel = DoubleArray(size)
        val kernelImag = DoubleArray(size)
        var anchorPower = 0.0
        for (i in anchor.indices) {
            val v = anchor[anchor.lastIndex - i].toDouble()
            kernel[i] = v
            anchorPower += v * v
        }
        if (anchorPower < anchor.size * 40.0 * 40.0) return null
        val power = DoubleArray(audio.size + 1)
        for (i in audio.indices) {
            real[i] = audio[i].toDouble()
            power[i + 1] = power[i] + real[i] * real[i]
        }
        fft(real, imag, false)
        fft(kernel, kernelImag, false)
        for (i in real.indices) {
            val r = real[i] * kernel[i] - imag[i] * kernelImag[i]
            imag[i] = real[i] * kernelImag[i] + imag[i] * kernel[i]
            real[i] = r
        }
        fft(real, imag, true)
        var best = -1
        var score = MIN_CORRELATION
        val last = audio.size - anchor.size
        fun scoreAt(i: Int): Double {
            val energy = power[i + anchor.size] - power[i]
            if (energy < anchor.size * 40.0 * 40.0) return 0.0
            return real[i + anchor.lastIndex] / (size * sqrt(anchorPower * energy))
        }
        for (i in 0..last) {
            val value = scoreAt(i)
            if (value > score) {
                score = value
                best = i
            }
        }
        if (best < 0) return null
        for (i in 0..last) {
            if (abs(best - i) > SAMPLE_RATE / 3 && scoreAt(i) > score - MATCH_MARGIN) return null
        }
        return best
    }

    private fun fft(real: DoubleArray, imag: DoubleArray, inverse: Boolean) {
        var reversed = 0
        for (i in 1 until real.size) {
            var bit = real.size shr 1
            while (reversed and bit != 0) {
                reversed = reversed xor bit
                bit = bit shr 1
            }
            reversed = reversed xor bit
            if (i < reversed) {
                val r = real[i]
                real[i] = real[reversed]
                real[reversed] = r
                val im = imag[i]
                imag[i] = imag[reversed]
                imag[reversed] = im
            }
        }
        var span = 2
        while (span <= real.size) {
            val angle = (if (inverse) 2 else -2) * PI / span
            val c = cos(angle)
            val s = sin(angle)
            for (start in real.indices step span) {
                var wr = 1.0
                var wi = 0.0
                for (i in start until start + span / 2) {
                    val j = i + span / 2
                    val r = wr * real[j] - wi * imag[j]
                    val im = wr * imag[j] + wi * real[j]
                    real[j] = real[i] - r
                    imag[j] = imag[i] - im
                    real[i] += r
                    imag[i] += im
                    val nextReal = wr * c - wi * s
                    wi = wr * s + wi * c
                    wr = nextReal
                }
            }
            span *= 2
        }
    }
}
