package com.singam.lionlibrary.data

import android.graphics.Bitmap
import com.singam.lionlibrary.data.remote.GitHubAvatarCache
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class GitHubAvatarCacheTest {
    @get:Rule val directory = TemporaryFolder()

    private var nextImage: ByteArray? = null
    private val requests = mutableListOf<String>()
    private val client =
        OkHttpClient.Builder()
            .addInterceptor { chain ->
                requests += chain.request().url.toString()
                val bytes = nextImage ?: throw IOException("Offline")
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(bytes.toResponseBody("image/png".toMediaType()))
                    .build()
            }
            .build()

    private fun image(size: Int) =
        ByteArrayOutputStream()
            .apply {
                Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                    .compress(Bitmap.CompressFormat.PNG, 100, this)
            }
            .toByteArray()

    // A new instance each time ensures the picture survives process restarts.
    private fun widths() = runBlocking {
        GitHubAvatarCache(directory.root, client).load(42).toList().map { it.width }
    }

    @Test
    fun showsCachedPictureFirstAndRefreshesOnlyWhenStale() {
        nextImage = image(12)
        assertEquals(listOf(12), widths())
        nextImage = image(24)
        assertEquals(listOf(12), widths())
        assertEquals(listOf("https://avatars.githubusercontent.com/u/42?s=160"), requests)
        assertTrue(directory.root.listFiles()!!.single().setLastModified(1000))
        assertEquals(listOf(12, 24), widths())
        assertEquals(listOf(24), widths())
        assertEquals(2, requests.size)
    }

    @Test
    fun offlineAndInvalidResponsesKeepTheLastGoodPicture() {
        assertTrue(widths().isEmpty())
        nextImage = image(12)
        assertEquals(listOf(12), widths())
        assertTrue(directory.root.listFiles()!!.single().setLastModified(1000))
        nextImage = "invalid".toByteArray()
        assertEquals(listOf(12), widths())
        nextImage = null
        assertEquals(listOf(12), widths())
        assertEquals(4, requests.size)
    }
}
