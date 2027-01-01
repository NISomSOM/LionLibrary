package com.singam.lionlibrary.presentation.player.engine

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ForwardingRenderer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener

/**
 * Media3 has no subtitle offset, so the text renderer is asked for the cues at (playback position −
 * delay): a positive delay shows subtitles later, a negative one earlier. Earlier works as far
 * ahead as the player has buffered, which covers the ±60 s range the UI allows for sidecar files
 * and normal embedded tracks.
 */
@OptIn(UnstableApi::class)
internal class DelayedTextRenderer(renderer: Renderer) : ForwardingRenderer(renderer) {
    // Written on the main thread, read on the playback thread.
    @Volatile var delayUs: Long = 0L

    override fun render(positionUs: Long, elapsedRealtimeUs: Long) {
        super.render(positionUs - delayUs, elapsedRealtimeUs)
    }
}

/** Default renderers with every text renderer wrapped so its timing can be shifted. */
@OptIn(UnstableApi::class)
internal class DelayableRenderersFactory(
    context: Context,
    subtitleStyle: SubtitleStyle,
) : DefaultRenderersFactory(context) {
    // Audio drives the playback clock. Reporting a later position advances video and
    // cues relative to the sound, so positive offsets make the sound arrive later.
    @Volatile var audioDelayUs = 0L

    override fun buildVideoRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        eventHandler: Handler,
        eventListener: VideoRendererEventListener,
        allowedVideoJoiningTimeMs: Long,
        out: ArrayList<Renderer>,
    ) {
        val first = out.size
        super.buildVideoRenderers(
            context,
            extensionRendererMode,
            mediaCodecSelector,
            enableDecoderFallback,
            eventHandler,
            eventListener,
            allowedVideoJoiningTimeMs,
            out,
        )
        // Keep extension renderers, their ordering and the codec fallback policy.
        for (index in first until out.size) {
            if (out[index].javaClass == MediaCodecVideoRenderer::class.java) {
                out[index] =
                    MovieVideoRenderer(
                        MediaCodecVideoRenderer.Builder(context)
                            .setCodecAdapterFactory(codecAdapterFactory)
                            .setMediaCodecSelector(mediaCodecSelector)
                            .setEnableDecoderFallback(enableDecoderFallback)
                            .setEventHandler(eventHandler)
                            .setEventListener(eventListener)
                            .setAllowedJoiningTimeMs(allowedVideoJoiningTimeMs)
                            .setMaxDroppedFramesToNotify(MAX_DROPPED_VIDEO_FRAME_COUNT_TO_NOTIFY)
                    )
                break
            }
        }
    }

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioOutputPlaybackParams: Boolean,
    ): AudioSink? {
        val sink =
            super.buildAudioSink(context, enableFloatOutput, enableAudioOutputPlaybackParams)
                ?: return null
        return object : ForwardingAudioSink(sink) {
            override fun getCurrentPositionUs(sourceEnded: Boolean): Long {
                val position = super.getCurrentPositionUs(sourceEnded)
                return if (position == AudioSink.CURRENT_POSITION_NOT_SET) position
                else position + audioDelayUs
            }
        }
    }

    private val outline = SubtitleOutline(subtitleStyle)
    val textRenderers = mutableListOf<DelayedTextRenderer>()

    override fun buildTextRenderers(
        context: Context,
        output: TextOutput,
        outputLooper: Looper,
        extensionRendererMode: Int,
        out: ArrayList<Renderer>,
    ) {
        val first = out.size
        val styledOutput = TextOutput { group ->
            val cues = group.cues.map { it.withDefaultStyle(outline) }
            output.onCues(CueGroup(cues, group.presentationTimeUs))
        }
        super.buildTextRenderers(context, styledOutput, outputLooper, extensionRendererMode, out)
        for (index in first until out.size) {
            out[index] = DelayedTextRenderer(out[index]).also(textRenderers::add)
        }
    }
}
