package com.singam.lionlibrary.presentation.player.engine

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ForwardingExtractor
import androidx.media3.extractor.ForwardingExtractorOutput
import androidx.media3.extractor.ForwardingExtractorsFactory
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.TrackAwareSeekMap
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.mkv.MatroskaExtractor

/** Reuse the per-track cue table Media3 has already read for playback. */
@OptIn(UnstableApi::class)
internal class MatroskaDialogueIndex : ForwardingExtractorsFactory(DefaultExtractorsFactory()) {
    private data class Index(val uri: Uri, val textTracks: List<Int>, val map: TrackAwareSeekMap)

    // Published by the loader thread, queried at finger-up on the player thread.
    @Volatile private var index: Index? = null

    override fun createExtractors(
        uri: Uri,
        responseHeaders: Map<String, List<String>>,
    ): Array<Extractor> {
        val extractors = super.createExtractors(uri, responseHeaders)
        for ((i, extractor) in extractors.withIndex()) {
            if (extractor !is MatroskaExtractor) continue
            extractors[i] =
                object : ForwardingExtractor(extractor) {
                    override fun init(output: ExtractorOutput) {
                        val ids = linkedSetOf<Int>()
                        super.init(
                            object : ForwardingExtractorOutput(output) {
                                override fun track(id: Int, type: Int): TrackOutput {
                                    if (type == C.TRACK_TYPE_TEXT) ids.add(id)
                                    val track = super.track(id, type)
                                    return if (type == C.TRACK_TYPE_VIDEO)
                                        MatroskaVideoOutput(track)
                                    else track
                                }

                                override fun seekMap(seekMap: SeekMap) {
                                    index =
                                        (seekMap as? TrackAwareSeekMap)?.let {
                                            Index(uri, ids.toList(), it)
                                        }
                                    super.seekMap(seekMap)
                                }
                            }
                        )
                    }
                }
        }
        return extractors
    }

    fun adjacent(uri: Uri, track: Int, timeMs: Long, step: DialogueStep): Long? {
        val current = index?.takeIf { it.uri == uri } ?: return null
        val id = current.textTracks.getOrNull(track) ?: return null
        return current.map.dialogueStart(id, timeMs, step)
    }
}

@OptIn(UnstableApi::class)
internal fun TrackAwareSeekMap.dialogueStart(id: Int, timeMs: Long, step: DialogueStep): Long? {
    // Without a subtitle index getSeekPoints silently returns video keyframes.
    if (!isSeekable(id)) return null
    // Query just beyond this millisecond. At an exact cue Media3 returns a single point.
    val points = getSeekPoints(timeMs * 1000 + 999, id)
    val last = points.first.timeUs / 1000
    return when (step) {
        DialogueStep.NEXT -> (points.second.timeUs / 1000).takeIf { it > timeMs }
        DialogueStep.LAST_STARTED -> last.takeIf { it <= timeMs }
        DialogueStep.PREVIOUS -> {
            if (last > timeMs || last <= 0) return null
            val previous = getSeekPoints(last * 1000 - 1, id).first.timeUs / 1000
            previous.takeIf { it < last }
        }
    }
}
