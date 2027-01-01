package com.singam.lionlibrary.presentation.player.engine

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.container.NalUnitUtil
import androidx.media3.extractor.ForwardingTrackOutput
import androidx.media3.extractor.TrackOutput

/**
 * Supply Media3's missing MKV dependency flags so it can skip non-reference frames during preroll.
 */
@OptIn(UnstableApi::class)
internal class MatroskaVideoOutput(output: TrackOutput) : ForwardingTrackOutput(output) {
    private var video: Format? = null
    private var nalStart = false
    private var nalLength = 0
    private var disposable = false

    override fun format(format: Format) {
        nalStart = false
        disposable = false
        video =
            when {
                format.drmInitData != null -> null
                format.sampleMimeType == MimeTypes.VIDEO_H264 -> format
                format.sampleMimeType == MimeTypes.VIDEO_H265 || isProfile8(format) ->
                    hevcLayers(format)?.let {
                        // Only the dependency parser sees HEVC. Keep the original Dolby Vision
                        // format and every byte (including RPU metadata) on the decoder path.
                        format
                            .buildUpon()
                            .setSampleMimeType(MimeTypes.VIDEO_H265)
                            .setMaxSubLayers(it)
                            .build()
                    }
                else -> null
            }
        super.format(format)
    }

    // MatroskaExtractor writes a start code followed by one or more reads of the NAL.
    // Always reset here too, since a seek can interrupt a sample before sampleMetadata.
    override fun sampleData(data: ParsableByteArray, length: Int) {
        nalStart = video != null && length == 4 && data.peekInt() == 1
        disposable = false
        super.sampleData(data, length)
    }

    override fun sampleData(input: DataReader, length: Int, allowEndOfInput: Boolean): Int {
        val format = video
        val first = nalStart
        nalStart = false
        if (!first || format == null || length < 3) {
            return super.sampleData(input, length, allowEndOfInput)
        }
        nalLength = length
        return super.sampleData(
            DataReader { data, offset, size ->
                val count = input.read(data, offset, size)
                // Require the beginning of a picture, never an arbitrary slice, AUD, SEI
                // or enhancement layer. Media3 then checks reference and temporal flags.
                if (count >= 3) {
                    val header = data[offset].toInt()
                    val firstSlice =
                        if (format.sampleMimeType == MimeTypes.VIDEO_H264) {
                            // Non-IDR slice with first_mb_in_slice == 0 (Exp-Golomb 1).
                            header in 0..127 && (header and 31) == 1 && data[offset + 1] < 0
                        } else {
                            // Base layer, valid temporal_id_plus1 and
                            // first_slice_segment_in_pic_flag.
                            header in 0..19 &&
                                data[offset + 1].toInt() in 1..7 &&
                                data[offset + 2] < 0
                        }
                    disposable =
                        firstSlice && !NalUnitUtil.isDependedOn(data, offset, count, format)
                }
                count
            },
            length,
            allowEndOfInput,
        )
    }

    override fun sampleMetadata(
        timeUs: Long,
        flags: Int,
        size: Int,
        offset: Int,
        cryptoData: TrackOutput.CryptoData?,
    ) {
        // The MKV extractor adds a four-byte start code before each NAL. Only classify
        // a single complete NAL. Pass multi-slice, supplemental and encrypted data through.
        val skip =
            disposable && size == nalLength + 4 && flags == 0 && offset == 0 && cryptoData == null
        nalStart = false
        disposable = false
        super.sampleMetadata(
            timeUs,
            if (skip) flags or C.BUFFER_FLAG_NOT_DEPENDED_ON else flags,
            size,
            offset,
            cryptoData,
        )
    }

    // Single-layer HEVC only. Never infer a base codec from the Dolby Vision MIME alone.
    private fun isProfile8(format: Format): Boolean {
        if (format.sampleMimeType != MimeTypes.VIDEO_DOLBY_VISION) return false
        val codecs = format.codecs ?: return false
        return codecs.startsWith("dvhe.08.") || codecs.startsWith("dvh1.08.")
    }

    // Media3 1.11 does not populate maxSubLayers on MKV tracks. Read it once from the
    // sequence parameter set. Missing or malformed configuration keeps ordinary decoding.
    private fun hevcLayers(format: Format): Int? {
        if (format.maxSubLayers > 0) return format.maxSubLayers
        for (data in format.initializationData) {
            var start = NalUnitUtil.findNalUnit(data, 0, data.size, BooleanArray(3))
            while (start + 5 < data.size) {
                val end = NalUnitUtil.findNalUnit(data, start + 3, data.size, BooleanArray(3))
                if (
                    NalUnitUtil.getH265NalUnitType(data, start) ==
                        NalUnitUtil.H265_NAL_UNIT_TYPE_SPS
                ) {
                    return try {
                        NalUnitUtil.parseH265SpsNalUnit(data, start + 3, end, null)
                            .maxSubLayersMinus1 + 1
                    } catch (_: RuntimeException) {
                        null
                    }
                }
                start = end
            }
        }
        return null
    }
}
