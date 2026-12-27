package com.singam.lionlibrary.data.intro

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.extractor.DefaultExtractorInput
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.DiscardingTrackOutput
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.metadata.Chapter
import androidx.media3.extractor.text.SubtitleParser
import com.singam.lionlibrary.BuildConfig
import com.singam.lionlibrary.domain.model.IntroHint
import com.singam.lionlibrary.domain.model.PlaybackChapter
import com.singam.lionlibrary.domain.model.SkipSegmentPolicy
import com.singam.lionlibrary.domain.model.SkipSegmentType
import java.io.EOFException
import java.io.IOException
import java.util.ArrayDeque
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.ensureActive

/** Audio-only use of LionLibrary's Media3 demuxers, including MKV with Dolby Digital Plus. */
@OptIn(UnstableApi::class)
internal class EpisodeAudioSource(
    context: Context,
    private val uri: Uri,
    private val coroutine: CoroutineContext,
) : AutoCloseable, ExtractorOutput {
    data class Packet(val timeUs: Long, val bytes: ByteArray)

    private val source = DefaultDataSource.Factory(context).createDataSource()
    private val discard = DiscardingTrackOutput()
    private val audioTracks = mutableMapOf<Int, AudioTrack>()
    private val packets = ArrayDeque<Packet>()
    private val position = PositionHolder()
    private var input: DefaultExtractorInput? = null
    private var extractor: Extractor? = null
    private var map: SeekMap? = null
    private var primary: AudioTrack? = null
    private var tracksEnded = false

    val format: Format?
        get() = primary?.format

    val durationMs: Long?
        get() = map?.durationUs?.takeIf { it > 0 }?.div(1_000)

    fun chapterIntro(): IntroHint? {
        val chapters =
            format
                ?.metadata
                ?.getEntriesOfType(Chapter::class.java)
                .orEmpty()
                .filterNot { it.isHidden }
                .map {
                    PlaybackChapter(
                        it.startTimeMs,
                        it.endTimeMs.takeIf { end -> end >= 0 },
                        it.title?.value,
                    )
                }
        return SkipSegmentPolicy.fromChapters(chapters, durationMs ?: 0L).firstNotNullOfOrNull {
            segment ->
            segment.endMs
                ?.takeIf { segment.type == SkipSegmentType.INTRO }
                ?.let { IntroHint(segment.startMs, it) }
        }
    }

    fun open(): Boolean {
        val beginning = openAt(0)
        val candidates =
            DefaultExtractorsFactory()
                // This extractor consumes audio only. Skip parsing embedded captions.
                .setSubtitleParserFactory(SubtitleParser.Factory.UNSUPPORTED)
                .createExtractors(uri, emptyMap())
        extractor = candidates.firstOrNull { candidate ->
            try {
                candidate.sniff(beginning)
            } catch (_: EOFException) {
                false
            } finally {
                beginning.resetPeekPosition()
            }
        }
        val selected =
            extractor
                ?: run {
                    if (BuildConfig.DEBUG) Log.i("IntroMatch", "No demuxer recognized the file")
                    return false
                }
        selected.init(this)
        while (map == null || primary == null) {
            if ((tracksEnded && primary == null) || !pump()) {
                if (BuildConfig.DEBUG) Log.i("IntroMatch", "No demuxer audio format or duration")
                return false
            }
        }
        return true
    }

    fun seekBefore(timeUs: Long) {
        if (timeUs < 1_000_000 || map?.isSeekable != true) return
        val point = checkNotNull(map).getSeekPoints(timeUs - 1_000_000).first
        if (point.position <= checkNotNull(input).position) return
        packets.clear()
        audioTracks.values.forEach { it.clear() }
        checkNotNull(extractor).seek(point.position, point.timeUs)
        openAt(point.position)
    }

    fun packet(): Packet? {
        while (packets.isEmpty()) if (!pump()) return null
        return packets.removeFirst()
    }

    private fun openAt(offset: Long): DefaultExtractorInput {
        if (input != null) source.close()
        val available = source.open(DataSpec.Builder().setUri(uri).setPosition(offset).build())
        val length = if (available == C.LENGTH_UNSET.toLong()) available else offset + available
        return DefaultExtractorInput(source, offset, length).also { input = it }
    }

    private fun pump(): Boolean {
        coroutine.ensureActive()
        return when (checkNotNull(extractor).read(checkNotNull(input), position)) {
            Extractor.RESULT_END_OF_INPUT -> false
            Extractor.RESULT_SEEK -> {
                openAt(position.position)
                true
            }
            else -> true
        }
    }

    override fun track(id: Int, type: Int): TrackOutput =
        if (type == C.TRACK_TYPE_AUDIO) audioTracks.getOrPut(id) { AudioTrack() } else discard

    override fun endTracks() {
        tracksEnded = true
        primary =
            audioTracks.values.firstOrNull { track ->
                (track.format?.selectionFlags ?: 0) and C.SELECTION_FLAG_DEFAULT != 0
            } ?: audioTracks.values.firstOrNull()
    }

    override fun seekMap(seekMap: SeekMap) {
        map = seekMap
    }

    override fun close() {
        try {
            extractor?.release()
        } finally {
            source.close()
        }
    }

    private inner class AudioTrack : TrackOutput {
        var format: Format? = null
            private set

        private var pending = ByteArray(16_384)
        private var used = 0

        override fun format(format: Format) {
            this.format = format
        }

        override fun sampleData(
            input: DataReader,
            length: Int,
            allowEndOfInput: Boolean,
            sampleDataPart: Int,
        ): Int {
            if (primary !== this || sampleDataPart != TrackOutput.SAMPLE_DATA_PART_MAIN)
                return discard.sampleData(input, length, allowEndOfInput, sampleDataPart)
            ensureSpace(length)
            val count = input.read(pending, used, length)
            if (count == C.RESULT_END_OF_INPUT) {
                if (allowEndOfInput) return count
                throw EOFException()
            }
            used += count
            return count
        }

        override fun sampleData(data: ParsableByteArray, length: Int, sampleDataPart: Int) {
            if (primary !== this || sampleDataPart != TrackOutput.SAMPLE_DATA_PART_MAIN) {
                data.skipBytes(length)
                return
            }
            ensureSpace(length)
            data.readBytes(pending, used, length)
            used += length
        }

        override fun sampleMetadata(
            timeUs: Long,
            flags: Int,
            size: Int,
            offset: Int,
            cryptoData: TrackOutput.CryptoData?,
        ) {
            if (primary !== this) return
            val end = used - offset
            val start = end - size
            if (start >= 0 && cryptoData == null && size > 0)
                packets.addLast(Packet(timeUs, pending.copyOfRange(start, end)))
            if (end in 0..used && offset > 0) pending.copyInto(pending, 0, end, used)
            used = if (end in 0..used) offset else 0
        }

        fun clear() {
            used = 0
        }

        private fun ensureSpace(length: Int) {
            if (length < 0 || used + length.toLong() > 4 * 1024 * 1024)
                throw IOException("Audio packet exceeds analysis buffer")
            if (used + length > pending.size) pending = pending.copyOf(used + length)
        }
    }
}
