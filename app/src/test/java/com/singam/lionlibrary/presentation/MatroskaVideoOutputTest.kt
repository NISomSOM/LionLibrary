package com.singam.lionlibrary.presentation

import android.app.Application
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.extractor.DiscardingTrackOutput
import androidx.media3.extractor.ForwardingTrackOutput
import androidx.media3.extractor.TrackOutput
import com.singam.lionlibrary.presentation.player.engine.MatroskaVideoOutput
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class MatroskaVideoOutputTest {
    private var result = -1
    private var forwarded: Format? = null
    private val output =
        MatroskaVideoOutput(
            object : ForwardingTrackOutput(DiscardingTrackOutput()) {
                override fun format(format: Format) {
                    forwarded = format
                }

                override fun sampleMetadata(
                    timeUs: Long,
                    flags: Int,
                    size: Int,
                    offset: Int,
                    cryptoData: TrackOutput.CryptoData?,
                ) {
                    result = flags
                }
            }
        )
    private val hevc =
        Format.Builder().setSampleMimeType(MimeTypes.VIDEO_H265).setMaxSubLayers(1).build()

    private fun nal(type: Int, layer: Int = 1) = sample((type shl 1), layer, 128)

    private fun sample(header: Int, second: Int, third: Int = 128) {
        output.sampleData(ParsableByteArray(byteArrayOf(0, 0, 0, 1)), 4)
        val bytes = byteArrayOf(header.toByte(), second.toByte(), third.toByte(), 3)
        output.sampleData(
            DataReader { data, offset, _ ->
                bytes.copyInto(data, offset)
                bytes.size
            },
            bytes.size,
            false,
        )
    }

    private fun flags(size: Int = 8, original: Int = 0): Int {
        output.sampleMetadata(0, original, size, 0, null)
        return result
    }

    @Test
    fun marksOnlyNonReferenceSlicesInTheHighestTemporalLayer() {
        output.format(hevc)
        nal(0)
        assertEquals(C.BUFFER_FLAG_NOT_DEPENDED_ON, flags())
        nal(1)
        assertEquals(0, flags())
        output.format(hevc.buildUpon().setMaxSubLayers(2).build())
        nal(0)
        assertEquals(0, flags())
        nal(0, 2)
        assertEquals(C.BUFFER_FLAG_NOT_DEPENDED_ON, flags())
    }

    @Test
    fun onlySingleNonReferenceAvcPicturesAreEligibleForPreroll() {
        output.format(Format.Builder().setSampleMimeType(MimeTypes.VIDEO_H264).build())
        sample(1, 128)
        assertEquals(C.BUFFER_FLAG_NOT_DEPENDED_ON, flags())
        for (header in listOf(33, 65, 97, 5, 6, 9, 129)) {
            sample(header, 128)
            assertEquals(0, flags())
        }
        sample(1, 64)
        assertEquals(0, flags())
        sample(1, 128)
        sample(1, 128)
        assertEquals(0, flags(size = 16))
        sample(1, 128)
        assertEquals(C.BUFFER_FLAG_KEY_FRAME, flags(original = C.BUFFER_FLAG_KEY_FRAME))
    }

    @Test
    fun profile8UsesHevcDependenciesWithoutChangingDolbyVisionOrMetadata() {
        for (codec in listOf("dvhe.08.06", "dvh1.08.09")) {
            val original =
                hevc
                    .buildUpon()
                    .setSampleMimeType(MimeTypes.VIDEO_DOLBY_VISION)
                    .setCodecs(codec)
                    .build()
            output.format(original)
            org.junit.Assert.assertSame(original, forwarded)
            nal(0)
            assertEquals(C.BUFFER_FLAG_NOT_DEPENDED_ON, flags())
            nal(1)
            assertEquals(0, flags())
            nal(0)
            nal(62) // RPU
            assertEquals(0, flags(16))
            nal(62)
            nal(0)
            assertEquals(0, flags(16))
            nal(0)
            assertEquals(
                C.BUFFER_FLAG_HAS_SUPPLEMENTAL_DATA,
                flags(original = C.BUFFER_FLAG_HAS_SUPPLEMENTAL_DATA),
            )
            output.format(original.buildUpon().setMaxSubLayers(Format.NO_VALUE).build())
            nal(0)
            assertEquals(0, flags())
        }
    }

    @Test
    fun ignoresOtherDolbyVisionProfilesAndIncompleteHevcPictures() {
        for (codec in
            listOf("dvhe.07.06", "dvav.09.06", "dav1.10.08", "dvhe.080.06", "hvc1.08.06")) {
            output.format(
                hevc
                    .buildUpon()
                    .setSampleMimeType(MimeTypes.VIDEO_DOLBY_VISION)
                    .setCodecs(codec)
                    .build()
            )
            nal(0)
            assertEquals(0, flags())
        }
        output.format(hevc.buildUpon().setSampleMimeType(MimeTypes.VIDEO_DOLBY_VISION).build())
        nal(0)
        assertEquals(0, flags())
        output.format(hevc)
        sample(0, 1, 0)
        assertEquals(0, flags())
        sample(0, 9)
        assertEquals(0, flags())
        nal(0)
        output.format(hevc)
        assertEquals(0, flags())
    }

    @Test
    fun leavesAmbiguousAndInterruptedSamplesAlone() {
        output.format(hevc)
        nal(0)
        nal(0)
        assertEquals(0, flags(16))
        nal(0)
        assertEquals(C.BUFFER_FLAG_KEY_FRAME, flags(original = C.BUFFER_FLAG_KEY_FRAME))
        nal(0)
        nal(1)
        assertEquals(0, flags())
        output.format(Format.Builder().setSampleMimeType(MimeTypes.VIDEO_H265).build())
        nal(0)
        assertEquals(0, flags())
        output.format(hevc.buildUpon().setSampleMimeType(MimeTypes.VIDEO_H264).build())
        nal(0)
        assertEquals(0, flags())
    }
}
