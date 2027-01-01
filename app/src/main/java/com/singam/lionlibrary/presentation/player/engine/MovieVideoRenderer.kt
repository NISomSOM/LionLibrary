package com.singam.lionlibrary.presentation.player.engine

import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import java.nio.ByteBuffer

/**
 * Surface buffers cannot be recalled on pause. At film rates a 50 ms scheduling horizon can already
 * have submitted two frames. Keep the next picture in the codec a little longer during normal
 * playback. On start or resume, let Media3 schedule it immediately against the audio clock. No
 * retiming, frame disposal, decoder flush or seek.
 */
@OptIn(UnstableApi::class)
internal class MovieVideoRenderer(builder: Builder) : MediaCodecVideoRenderer(builder) {
    private var firstAfterStart = true

    override fun onStarted() {
        firstAfterStart = true
        super.onStarted()
    }

    override fun onPositionReset(
        positionUs: Long,
        joining: Boolean,
        sampleStreamIsResetToKeyFrame: Boolean,
    ) {
        firstAfterStart = true
        super.onPositionReset(positionUs, joining, sampleStreamIsResetToKeyFrame)
    }

    override fun processOutputBuffer(
        positionUs: Long,
        elapsedRealtimeUs: Long,
        codec: MediaCodecAdapter?,
        buffer: ByteBuffer?,
        bufferIndex: Int,
        bufferFlags: Int,
        sampleCount: Int,
        bufferPresentationTimeUs: Long,
        isDecodeOnlyBuffer: Boolean,
        isLastBuffer: Boolean,
        format: Format,
    ): Boolean {
        val playingPicture = state == Renderer.STATE_STARTED && !isDecodeOnlyBuffer && !isLastBuffer
        if (
            playingPicture &&
                !firstAfterStart &&
                shouldHoldMovieFrame(
                    bufferPresentationTimeUs - positionUs,
                    playbackSpeed,
                    format.frameRate,
                )
        ) {
            // Media3 retries this same output on the next renderer tick.
            return false
        }
        val processed =
            super.processOutputBuffer(
                positionUs,
                elapsedRealtimeUs,
                codec,
                buffer,
                bufferIndex,
                bufferFlags,
                sampleCount,
                bufferPresentationTimeUs,
                isDecodeOnlyBuffer,
                isLastBuffer,
                format,
            )
        if (processed && playingPicture) firstAfterStart = false
        return processed
    }
}

// Allow one 10 ms renderer tick plus a display interval at 60 Hz. MKVs often omit
// DefaultDuration, so unknown cadence also uses this bound. Leave higher playback
// speeds and explicitly high frame rates on the native scheduling path.
internal fun shouldHoldMovieFrame(earlyUs: Long, speed: Float, frameRate: Float): Boolean =
    earlyUs > 26_000L &&
        speed == 1f &&
        (frameRate == Format.NO_VALUE.toFloat() || frameRate in 20f..30f)
