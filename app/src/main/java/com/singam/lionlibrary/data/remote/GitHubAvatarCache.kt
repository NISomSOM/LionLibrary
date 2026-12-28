package com.singam.lionlibrary.data.remote

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.singam.lionlibrary.util.KeyedMutex
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.OkHttpClient
import okhttp3.Request

/** Emit the last good avatar before checking GitHub, even if the device is offline. */
class GitHubAvatarCache(private val directory: File, base: OkHttpClient) {
    private val client = base.newBuilder().callTimeout(10, TimeUnit.SECONDS).build()
    private val locks = KeyedMutex<Long>()

    fun load(userId: Long): Flow<Bitmap> = flow {
        locks.withLock(userId) {
            val file = File(directory, "github-avatar-$userId")
            val cached = if (file.isFile) BitmapFactory.decodeFile(file.path) else null
            if (cached != null) {
                emit(cached)
                val age = System.currentTimeMillis() - file.lastModified()
                if (age in 0 until TimeUnit.MINUTES.toMillis(5)) return@withLock
            }
            refresh(userId, file)?.let { emit(it) }
        }
    }
        .flowOn(Dispatchers.IO)

    private suspend fun refresh(userId: Long, file: File): Bitmap? {
        val request =
            Request.Builder().url("https://avatars.githubusercontent.com/u/$userId?s=160").build()
        try {
            client.newCall(request).await().use { response ->
                if (response.code != 200 || response.body.contentType()?.type != "image")
                    return null
                val source = response.body.source()
                if (source.request(1024L * 1024 + 1)) return null
                val bytes = source.readByteArray()
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                if (bounds.outWidth !in 1..1024 || bounds.outHeight !in 1..1024) return null
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
                // Replace only after decoding and writing the entire response.
                val temp = File.createTempFile("avatar-", ".tmp", directory)
                try {
                    temp.writeBytes(bytes)
                    if (!temp.renameTo(file)) return null
                } finally {
                    temp.delete()
                }
                return bitmap
            }
        } catch (_: IOException) {
            return null
        }
    }
}
