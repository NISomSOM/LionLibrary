package com.singam.lionlibrary.presentation.player.engine

import android.content.Context
import android.media.MediaFormat
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.text.CueDecoder
import androidx.media3.extractor.text.DefaultSubtitleParserFactory
import androidx.media3.extractor.text.SubtitleParser
import androidx.media3.inspector.MediaExtractorCompat
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

enum class DialogueStep {
    NEXT,
    PREVIOUS,
    /** During a gap the last start belongs to the previous line, not a current one. */
    LAST_STARTED,
}

/** Times are on the subtitle clock. A null track index identifies a standalone subtitle file. */
fun interface DialogueNavigator {
    suspend fun adjacent(uri: Uri, trackIndex: Int?, timeMs: Long, step: DialogueStep): Long?
}

internal fun List<Long>.adjacentStart(timeMs: Long, step: DialogueStep): Long? {
    val index = binarySearch(timeMs)
    val current = if (index >= 0) index else -index - 2
    return when (step) {
        DialogueStep.NEXT -> getOrNull(current + 1)
        DialogueStep.PREVIOUS -> getOrNull(current - 1)
        DialogueStep.LAST_STARTED -> getOrNull(current)
    }
}

@OptIn(UnstableApi::class)
internal class AndroidDialogueNavigator(private val context: Context) : DialogueNavigator {
    // Keep only timing data for the last sidecar. Never retain subtitle text or scan at startup.
    private var sidecar: Pair<Uri, List<Long>>? = null

    override suspend fun adjacent(
        uri: Uri,
        trackIndex: Int?,
        timeMs: Long,
        step: DialogueStep,
    ): Long? {
        if (trackIndex != null) {
            return withContext(Dispatchers.IO) { embedded(uri, trackIndex, timeMs, step) }
        }
        val starts =
            sidecar?.takeIf { it.first == uri }?.second
                ?: withContext(Dispatchers.IO) { readSidecar(uri) }.also { sidecar = uri to it }
        return starts.adjacentStart(timeMs, step)
    }

    private suspend fun readSidecar(uri: Uri): List<Long> {
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        val stream = context.contentResolver.openInputStream(uri) ?: throw IOException()
        stream.use {
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = it.read(buffer)
                if (count < 0) break
                if (bytes.size() + count > 8 * 1024 * 1024) throw IOException()
                bytes.write(buffer, 0, count)
            }
        }
        val format = Format.Builder().setSampleMimeType(subtitleMime(uri)).build()
        val parser = DefaultSubtitleParserFactory().create(format)
        val starts = sortedSetOf<Long>()
        parser.parse(bytes.toByteArray(), SubtitleParser.OutputOptions.allCues()) { group ->
            if (group.startTimeUs >= 0 && group.cues.any { !it.text.isNullOrBlank() }) {
                starts.add(group.startTimeUs / 1000)
            }
        }
        return starts.toList()
    }

    /** Open a separate demuxer near the touched line. Never seek the playing decoder to probe. */
    private suspend fun embedded(
        uri: Uri,
        trackIndex: Int,
        timeMs: Long,
        step: DialogueStep,
    ): Long? {
        val extractor = MediaExtractorCompat(context)
        try {
            // Keep the URI so the extractor can reopen it when seeking. The context overload
            // closes the provider file descriptor after reading the track headers.
            extractor.setDataSource(uri, 0L)
            val tracks =
                (0 until extractor.trackCount).filter {
                    MimeTypes.isText(extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME))
                }
            val selected = tracks.getOrNull(trackIndex) ?: throw IOException()
            val mime = extractor.getTrackFormat(selected).getString(MediaFormat.KEY_MIME)
            extractor.selectTrack(selected)
            val decoder = CueDecoder()
            // Widen the look-back only if a long silence separates the lines.
            val forward = step == DialogueStep.NEXT
            var lookBack = if (forward) 2_000L else 12_000L
            while (true) {
                val start = (timeMs - lookBack).coerceAtLeast(0)
                extractor.seekTo(start * 1000, MediaExtractorCompat.SEEK_TO_PREVIOUS_SYNC)
                val starts = sortedSetOf<Long>()
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val at = extractor.sampleTime
                    if (at < 0) break
                    val ms = at / 1000
                    if (!forward && ms > timeMs) break
                    if (extractor.hasDialogue(mime, decoder)) {
                        if (ms > timeMs) return ms
                        starts.add(ms)
                    }
                    if (!extractor.advance()) break
                }
                val result = starts.toList().adjacentStart(timeMs, step)
                if (forward || start == 0L || result != null) return result
                lookBack *= 4
            }
        } finally {
            extractor.release()
        }
    }

    // MP4 timed text includes empty samples that only clear the preceding dialogue.
    private fun MediaExtractorCompat.hasDialogue(mime: String?, decoder: CueDecoder): Boolean {
        if (sampleSize !in 1L..1_048_576L) return false
        if (mime == MimeTypes.APPLICATION_TX3G) return sampleSize > 2
        if (mime != MimeTypes.APPLICATION_MEDIA3_CUES) return true
        val buffer = ByteBuffer.allocate(sampleSize.toInt())
        val size = readSampleData(buffer, 0)
        return size > 0 &&
            decoder.decode(sampleTime, buffer.array(), 0, size).cues.any {
                it.bitmap != null || !it.text.isNullOrBlank()
            }
    }
}

internal fun subtitleMime(uri: Uri): String =
    when (uri.path?.substringAfterLast('.')?.lowercase()) {
        "vtt" -> MimeTypes.TEXT_VTT
        "ass",
        "ssa" -> MimeTypes.TEXT_SSA
        else -> MimeTypes.APPLICATION_SUBRIP
    }
