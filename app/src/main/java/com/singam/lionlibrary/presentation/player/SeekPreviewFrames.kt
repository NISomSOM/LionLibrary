package com.singam.lionlibrary.presentation.player

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import java.io.IOException
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** One decoder per video. Obsolete requests waiting for the decoder are cancelled by Compose. */
internal class SeekPreviewFrames(private val context: Context, private val uri: Uri) {
    private val lock = Mutex()
    private var reader: MediaMetadataRetriever? = null
    private var unavailable = false
    // At most 8 MiB of 256 x 144 ARGB previews. Never recycle images still being drawn.
    private val cache = LruCache<Long, ImageBitmap>(56)

    suspend fun frame(ms: Long): ImageBitmap? {
        cache.get(ms)?.let {
            return it
        }
        return lock.withLock {
            cache.get(ms)?.let {
                return it
            }
            if (unavailable) return null
            withContext(Dispatchers.IO) {
                try {
                    val source =
                        reader
                            ?: MediaMetadataRetriever().also {
                                reader = it
                                it.setDataSource(context, uri)
                            }
                    val timeUs = ms * 1000L
                    val mode = MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                    val bitmap =
                        if (Build.VERSION.SDK_INT >= 27) {
                            source.getScaledFrameAtTime(timeUs, mode, 256, 144)
                        } else {
                            source.getFrameAtTime(timeUs, mode)?.let { original ->
                                Bitmap.createScaledBitmap(original, 256, 144, true).also {
                                    if (it !== original) original.recycle()
                                }
                            }
                        }
                    bitmap?.asImageBitmap()?.also { cache.put(ms, it) }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: RuntimeException) {
                    // Some providers and codecs support playback but not frame extraction.
                    unavailable = true
                    null
                } catch (_: IOException) {
                    unavailable = true
                    null
                }
            }
        }
    }

    suspend fun release() =
        withContext(NonCancellable + Dispatchers.IO) {
            lock.withLock {
                try {
                    reader?.release()
                } catch (_: IOException) {
                    // The provider may already be closed.
                } finally {
                    reader = null
                }
            }
        }
}

@Composable
internal fun rememberSeekFrames(path: String?, session: Long, active: Boolean): SeekPreviewFrames? {
    val context = LocalContext.current.applicationContext
    val frames =
        remember(session, path) {
            path
                ?.let { Uri.parse(it) }
                ?.takeIf { it.scheme in listOf("file", "content", null) }
                ?.let { SeekPreviewFrames(context, it) }
        }
    if (active && frames != null) {
        LaunchedEffect(frames) {
            try {
                awaitCancellation()
            } finally {
                frames.release()
            }
        }
    }
    return frames
}
