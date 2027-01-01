package com.singam.lionlibrary.data

import android.app.Application
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import com.singam.lionlibrary.data.player.LocalMediaDataSource
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class LocalMediaDataSourceTest {
    private val bytes = ByteArray(150_000) { (it % 251).toByte() }
    private val upstream = ByteArrayDataSource(bytes)
    private var reads = 0
    private val source =
        LocalMediaDataSource(
            object : DataSource by upstream {
                override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                    reads++
                    return upstream.read(buffer, offset, length)
                }
            }
        )
    private val movie = DataSpec(Uri.parse("content://example/movie"))

    @Test
    fun batchesTinyCueReadsWithoutLosingBytesAtBufferBoundaries() {
        assertEquals(bytes.size.toLong(), source.open(movie))
        val copy = ByteArray(bytes.size)
        for (i in bytes.indices) assertEquals(1, source.read(copy, i, 1))
        assertArrayEquals(bytes, copy)
        assertEquals(3, reads)
        assertEquals(0, source.read(copy, 0, 0))
        assertEquals(C.RESULT_END_OF_INPUT, source.read(copy, 0, 1))
        source.close()
    }

    @Test
    fun reopeningDiscardsUnreadBytesAndHonorsTheNewRange() {
        val copy = ByteArray(10)
        source.open(movie)
        source.read(copy, 0, 1)
        source.close()
        assertEquals(6L, source.open(movie.subrange(90000, 6)))
        assertEquals(6, source.read(copy, 2, 8))
        assertArrayEquals(bytes.copyOfRange(90000, 90006), copy.copyOfRange(2, 8))
        assertEquals(C.RESULT_END_OF_INPUT, source.read(copy, 0, 1))
        source.close()
    }

    @Test
    fun networkReadsRemainUnbuffered() {
        val copy = ByteArray(2)
        source.open(DataSpec(Uri.parse("https://example.org/movie")))
        source.read(copy, 0, 1)
        source.read(copy, 1, 1)
        assertEquals(2, reads)
        source.close()
    }
}
