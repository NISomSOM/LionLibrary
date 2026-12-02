package com.singam.lionlibrary.data.intro

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaCodecList
import android.media.MediaFormat
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.util.MediaFormatUtil
import androidx.media3.common.util.UnstableApi
import com.singam.lionlibrary.BuildConfig
import com.singam.lionlibrary.domain.model.IntroHint
import com.singam.lionlibrary.domain.usecase.IntroThemeMatcher
import java.nio.ByteOrder
import kotlin.math.abs
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** An isolated audio-only decoder. The player does not share its track selection or codec. */
@OptIn(UnstableApi::class)
internal class EpisodeAudioReader(private val context: Context) {
    data class Info(val durationMs: Long, val chapter: IntroHint?)

    private val dolby = VlcDolbyAudioDecoder(context)

    suspend fun inspect(uri: Uri): Info? =
        EpisodeAudioSource(context, uri, currentCoroutineContext()).use { source ->
            if (!source.open()) return@use null
            val duration =
                source.durationMs
                    ?: run {
                        if (BuildConfig.DEBUG)
                            Log.i("IntroMatch", "Episode duration is unavailable")
                        return@use null
                    }
            Info(duration, source.chapterIntro())
        }

    suspend fun read(uri: Uri, startMs: Long, endMs: Long): ShortArray? =
        EpisodeAudioSource(context, uri, currentCoroutineContext()).use { source ->
            if (!source.open()) return@use null
            val track = source.format ?: return@use null
            val mime = track.sampleMimeType ?: return@use null
            source.seekBefore(startMs * 1_000)
            val format = MediaFormatUtil.createMediaFormatFromFormat(track)
            format.setInteger(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
            val decoder = MediaCodecList(MediaCodecList.REGULAR_CODECS).findDecoderForFormat(format)
            if (decoder == null) {
                return@use when (mime) {
                    "audio/ac3",
                    "audio/eac3",
                    "audio/eac3-joc" -> dolby.read(source, mime, startMs, endMs)
                    else -> null
                }
            }
            val codec = MediaCodec.createByCodecName(decoder)
            try {
                codec.configure(format, null, null, 0)
                codec.start()
                decode(source, codec, startMs, endMs).also {
                    if (BuildConfig.DEBUG)
                        Log.i(
                            "IntroMatch",
                            "Audio window $mime $startMs-$endMs: ${it?.size} samples",
                        )
                }
            } finally {
                codec.release()
            }
        }

    private suspend fun decode(
        source: EpisodeAudioSource,
        codec: MediaCodec,
        startMs: Long,
        endMs: Long,
    ): ShortArray? {
        val sampleRate = IntroThemeMatcher.SAMPLE_RATE
        val bins = ((endMs - startMs) * sampleRate / 1_000).toInt()
        val sums = IntArray(bins)
        val counts = IntArray(bins)
        val info = MediaCodec.BufferInfo()
        var fedEnd = false
        var outputEnd = false
        var format: MediaFormat? = null
        var previousRate = 0
        var nextClock = 0L
        var lastProgress = SystemClock.elapsedRealtime()
        // Enough extra input to complete the final PCM buffer, even with packet padding.
        val endUs = endMs * 1_000
        while (!outputEnd && SystemClock.elapsedRealtime() - lastProgress < 5_000) {
            currentCoroutineContext().ensureActive()
            if (!fedEnd) {
                val input = codec.dequeueInputBuffer(5_000)
                if (input >= 0) {
                    val buffer = checkNotNull(codec.getInputBuffer(input))
                    val packet = source.packet()
                    if (packet == null || packet.timeUs > endUs + 250_000) {
                        codec.queueInputBuffer(input, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        fedEnd = true
                    } else {
                        buffer.put(packet.bytes)
                        codec.queueInputBuffer(input, 0, packet.bytes.size, packet.timeUs, 0)
                    }
                    lastProgress = SystemClock.elapsedRealtime()
                }
            }
            val output = codec.dequeueOutputBuffer(info, 5_000)
            if (output == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) format = codec.outputFormat
            if (output < 0) continue
            try {
                outputEnd =
                    info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0 ||
                        info.presentationTimeUs >= endUs
                val pcm = format ?: codec.outputFormat
                if (
                    pcm.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                        pcm.getInteger(MediaFormat.KEY_PCM_ENCODING) !=
                            AudioFormat.ENCODING_PCM_16BIT
                )
                    return null
                if (info.size > 0 && info.presentationTimeUs < endUs) {
                    val rate = pcm.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    val channels = pcm.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    if (rate <= 0 || channels <= 0) return null
                    val buffer = checkNotNull(codec.getOutputBuffer(output))
                    buffer.position(info.offset)
                    buffer.limit(info.offset + info.size)
                    val samples = buffer.slice().order(ByteOrder.nativeOrder()).asShortBuffer()
                    val divisor = rate * 1_000_000L
                    val oneSample = sampleRate * 1_000_000L
                    val timestamp = (info.presentationTimeUs - startMs * 1_000) * rate * sampleRate
                    // Matroska packet timestamps can round to milliseconds. Follow the PCM sample
                    // clock across adjacent buffers and reset it for a real timestamp gap.
                    var clock =
                        if (
                            rate == previousRate &&
                                abs(timestamp - nextClock) <= 2_000L * rate * sampleRate
                        )
                            nextClock
                        else timestamp
                    while (samples.remaining() >= channels) {
                        val bin = Math.floorDiv(clock, divisor).toInt()
                        if (bin >= bins) break
                        var mono = 0
                        repeat(channels) { mono += samples.get().toInt() }
                        if (bin >= 0) {
                            sums[bin] += mono / channels
                            counts[bin]++
                        }
                        clock += oneSample
                    }
                    previousRate = rate
                    nextClock = clock
                }
                lastProgress = SystemClock.elapsedRealtime()
            } finally {
                codec.releaseOutputBuffer(output, false)
            }
        }
        if (!outputEnd || counts.count { it > 0 } < bins * 9L / 10) return null
        return ShortArray(bins) { i -> if (counts[i] == 0) 0 else (sums[i] / counts[i]).toShort() }
    }
}
