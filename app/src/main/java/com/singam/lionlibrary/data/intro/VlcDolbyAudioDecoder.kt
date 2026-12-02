package com.singam.lionlibrary.data.intro

import android.content.Context
import android.util.Log
import com.singam.lionlibrary.BuildConfig
import com.singam.lionlibrary.domain.usecase.IntroThemeMatcher
import java.io.File
import java.io.RandomAccessFile
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer

/** Reuses the bundled software decoder on devices where MediaCodec does not expose Dolby PCM. */
internal class VlcDolbyAudioDecoder(private val context: Context) {
    suspend fun read(
        source: EpisodeAudioSource,
        mime: String,
        startMs: Long,
        endMs: Long,
    ): ShortArray? {
        val directory = File(context.cacheDir, "intro_audio")
        if (!directory.isDirectory && !directory.mkdirs()) return null
        val input = File(directory, if (mime == "audio/ac3") "window.ac3" else "window.eac3")
        val output = File(directory, "window.wav")
        output.delete()
        try {
            val startUs = startMs * 1_000
            val firstUs =
                input.outputStream().buffered().use { stream ->
                    var first: Long? = null
                    while (true) {
                        val packet = source.packet() ?: break
                        if (packet.timeUs < startUs - 160_000) continue
                        if (packet.timeUs > endMs * 1_000 + 250_000) break
                        if (first == null) first = packet.timeUs
                        stream.write(packet.bytes)
                    }
                    first
                } ?: return null
            if (firstUs > startUs + 64_000) return null

            // Decode just the extracted audio packets with no surface or audible output.
            val wav = transcode(input, output)
            val samples = if (wav) readWav(output, firstUs, startUs, endMs * 1_000) else null
            if (BuildConfig.DEBUG)
                Log.i(
                    "IntroMatch",
                    "Dolby audio window $startMs-$endMs: input=${input.length()}, output=${output.length()}, samples=${samples?.size}",
                )
            return samples
        } finally {
            input.delete()
            output.delete()
        }
    }

    private suspend fun transcode(input: File, output: File): Boolean {
        val vlc = LibVLC(context, arrayListOf("--aout=dummy", "--no-video", "--no-spu"))
        try {
            val player = MediaPlayer(vlc)
            try {
                val finished = CompletableDeferred<Boolean>()
                player.setEventListener { event ->
                    when (event.type) {
                        MediaPlayer.Event.EndReached -> finished.complete(true)
                        MediaPlayer.Event.EncounteredError -> finished.complete(false)
                    }
                }
                val media = Media(vlc, input.absolutePath)
                try {
                    media.setHWDecoderEnabled(false, false)
                    media.addOption(":demux=${input.extension}")
                    media.addOption(":no-sout-keep")
                    media.addOption(
                        ":sout=#transcode{acodec=s16l,channels=1,samplerate=8000}" +
                            ":std{access=file,mux=wav,dst=${output.absolutePath}}"
                    )
                    player.media = media
                } finally {
                    media.release()
                }
                player.play()
                return withTimeoutOrNull(25_000) { finished.await() } == true
            } finally {
                player.setEventListener(null)
                player.stop()
                player.release()
            }
        } finally {
            vlc.release()
        }
    }

    private fun readWav(
        file: File,
        firstUs: Long,
        startUs: Long,
        endUs: Long,
    ): ShortArray? {
        if (file.length() < 44) return null
        RandomAccessFile(file, "r").use { wav ->
            if (wav.readInt() != 0x52494646) return null // RIFF
            wav.skipBytes(4)
            if (wav.readInt() != 0x57415645) return null // WAVE
            var rate = 0
            while (wav.filePointer + 8 <= wav.length()) {
                val chunk = wav.readInt()
                val size = Integer.reverseBytes(wav.readInt()).toLong() and 0xffffffffL
                val start = wav.filePointer
                if (size > wav.length() - start) return null
                when (chunk) {
                    0x666d7420 -> { // fmt
                        if (size < 16 || wav.shortLE() != 1 || wav.shortLE() != 1) return null
                        rate = Integer.reverseBytes(wav.readInt())
                        wav.skipBytes(6)
                        if (wav.shortLE() != 16) return null
                    }
                    0x64617461 -> { // data
                        if (rate != 8_000) return null
                        val factor = rate / IntroThemeMatcher.SAMPLE_RATE
                        val length =
                            ((endUs - startUs) * IntroThemeMatcher.SAMPLE_RATE / 1_000_000).toInt()
                        val first = ((startUs - firstUs) * rate / 1_000_000).toInt()
                        val leading = (-first / factor).coerceAtLeast(0)
                        val remaining = (size / 2 - first.coerceAtLeast(0)) / factor
                        if (remaining < length * 9L / 10 || leading >= length) return null
                        val read = minOf(length - leading, remaining.toInt())
                        wav.seek(start + 2L * first.coerceAtLeast(0))
                        val bytes = ByteArray(read * factor * 2)
                        wav.readFully(bytes)
                        val pcm =
                            java.nio.ByteBuffer.wrap(bytes)
                                .order(java.nio.ByteOrder.LITTLE_ENDIAN)
                                .asShortBuffer()
                        return ShortArray(length) { index ->
                            if (index < leading || index >= leading + read) 0
                            else {
                                var sum = 0
                                repeat(factor) { sum += pcm.get() }
                                (sum / factor).toShort()
                            }
                        }
                    }
                }
                wav.seek(start + size + (size and 1L))
            }
            return null
        }
    }

    private fun RandomAccessFile.shortLE() = java.lang.Short.reverseBytes(readShort()).toInt()
}
