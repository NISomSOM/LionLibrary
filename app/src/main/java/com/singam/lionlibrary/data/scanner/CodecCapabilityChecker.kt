package com.singam.lionlibrary.data.scanner

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.ffmpeg.FfmpegLibrary
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.inspector.MetadataRetriever
import com.google.common.util.concurrent.ListenableFuture
import com.singam.lionlibrary.data.player.LocalMediaDataSource
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

@OptIn(UnstableApi::class)
object CodecCapabilityChecker {

    private const val TAG = "CodecCapabilityChecker"

    // 5s timeout for probing.
    private const val PROBE_TIMEOUT_MS = 5_000L

    private val videoCapabilityCache = ConcurrentHashMap<VideoCapabilityKey, Boolean>()

    // These formats can depend on optional platform decoders or the bundled FFmpeg extension.
    private val OPTIONAL_AUDIO_MIMES =
        setOf(
            MimeTypes.AUDIO_AC3, // "audio/ac3"
            MimeTypes.AUDIO_E_AC3, // "audio/eac3"
            MimeTypes.AUDIO_E_AC3_JOC, // "audio/eac3-joc" (Dolby Atmos)
            MimeTypes.AUDIO_DTS, // "audio/vnd.dts"
            MimeTypes.AUDIO_DTS_HD, // "audio/vnd.dts.hd"
            MimeTypes.AUDIO_DTS_EXPRESS, // "audio/vnd.dts.hd;profile=lbr"
            MimeTypes.AUDIO_TRUEHD, // "audio/true-hd"
            "audio/mlp", // "audio/mlp"
        )

    private data class VideoCapabilityKey(
        val mime: String,
        val codecs: String?,
        val width: Int,
        val height: Int,
        val frameRate: Float,
        val colorInfo: ColorInfo?,
    )

    // Share the renderer's codec/profile/HDR and device-workaround checks, not MIME alone.
    internal fun isVideoHardwareSupported(
        context: Context,
        format: Format,
    ): Boolean {
        val mime = format.sampleMimeType ?: return false
        val key =
            VideoCapabilityKey(
                mime,
                format.codecs,
                format.width,
                format.height,
                format.frameRate,
                format.colorInfo,
            )
        return videoCapabilityCache.getOrPut(key) {
            try {
                MediaCodecUtil.getDecoderInfosSoftMatch(
                        MediaCodecSelector.DEFAULT,
                        format,
                        false,
                        false,
                    )
                    .any { it.hardwareAccelerated && it.isFormatSupported(context, format) }
            } catch (_: Exception) {
                false
            }
        }
    }

    suspend fun supportsExoPlayback(context: Context, uri: Uri): Boolean {
        return withTimeoutOrNull(PROBE_TIMEOUT_MS) {
            try {
                val trackGroups = readTrackGroups(context, uri)

                val audioGroups = mutableListOf<TrackGroup>()
                val videoGroups = mutableListOf<TrackGroup>()

                for (i in 0 until trackGroups.length) {
                    val group = trackGroups.get(i)
                    if (group.type == C.TRACK_TYPE_AUDIO) audioGroups.add(group)
                    if (group.type == C.TRACK_TYPE_VIDEO) videoGroups.add(group)
                }

                if (audioGroups.isEmpty() && videoGroups.isEmpty()) {
                    Log.d(TAG, "Probe: NO TRACKS FOUND in $uri ??? fail safe to LIBVLC")
                    return@withTimeoutOrNull false
                }

                var allTracksSupported = true

                for (group in videoGroups) {
                    for (i in 0 until group.length) {
                        val format = group.getFormat(i)
                        val mime = format.sampleMimeType ?: ""

                        Log.d(
                            TAG,
                            "Probe: video track mime='$mime' ${format.width}x${format.height} in $uri",
                        )

                        if (!isVideoHardwareSupported(context, format)) {
                            Log.d(
                                TAG,
                                "Probe: NO HW DECODER for video mime='$mime' -> will assign LIBVLC",
                            )
                            allTracksSupported = false
                        }
                    }
                }

                for (group in audioGroups) {
                    for (i in 0 until group.length) {
                        val format = group.getFormat(i)
                        val mime = format.sampleMimeType ?: ""
                        val lang = format.language ?: "?"

                        Log.d(TAG, "Probe: audio track mime='$mime' lang='$lang' in $uri")

                        if (
                            mime in OPTIONAL_AUDIO_MIMES &&
                                !isOptionalAudioSupported(context, format, mime)
                        ) {
                            Log.d(TAG, "Probe: no audio decoder for '$mime' -> will assign LIBVLC")
                            allTracksSupported = false
                        }
                    }
                }

                allTracksSupported
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                Log.d(TAG, "Probe error for $uri: ${e.message}")
                false
            }
        } ?: false
    }

    suspend fun videoHasHdr(context: Context, uri: Uri): Boolean? =
        withTimeoutOrNull(PROBE_TIMEOUT_MS) {
            try {
                val groups = readTrackGroups(context, uri)
                var hasVideo = false
                for (index in 0 until groups.length) {
                    val group = groups.get(index)
                    if (group.type != C.TRACK_TYPE_VIDEO) continue
                    for (track in 0 until group.length) {
                        hasVideo = true
                        val format = group.getFormat(track)
                        if (
                            format.sampleMimeType == MimeTypes.VIDEO_DOLBY_VISION ||
                                ColorInfo.isTransferHdr(format.colorInfo)
                        )
                            return@withTimeoutOrNull true
                    }
                }
                if (hasVideo) false else null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
        }

    private suspend fun readTrackGroups(context: Context, uri: Uri) =
        MetadataRetriever.Builder(context, MediaItem.Builder().setUri(uri).build())
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(
                    LocalMediaDataSource.factory(context),
                    // Probing only needs track headers. Playback still builds the full index.
                    DefaultExtractorsFactory()
                        .setMatroskaExtractorFlags(MatroskaExtractor.FLAG_DISABLE_SEEK_FOR_CUES),
                )
            )
            .build()
            .use { it.retrieveTrackGroups().await() }

    private fun isOptionalAudioSupported(context: Context, format: Format, mime: String): Boolean =
        FfmpegLibrary.supportsFormat(mime) ||
            MediaCodecUtil.getDecoderInfosSoftMatch(
                    MediaCodecSelector.DEFAULT,
                    format,
                    false,
                    false,
                )
                .any { it.isFormatSupported(context, format) }

    private suspend fun <T> ListenableFuture<T>.await(): T = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { cancel(true) }
        addListener(
            {
                try {
                    cont.resume(get())
                } catch (e: Exception) {
                    cont.resumeWithException(e)
                }
            },
            { command -> command.run() },
        )
    }
}
