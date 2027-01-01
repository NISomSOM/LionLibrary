package com.singam.lionlibrary.data.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource

/**
 * Matroska cue tables contain thousands of tiny fields. Reading each field directly from a document
 * provider can take seconds on removable storage. Read ahead only on local inputs.
 */
@OptIn(UnstableApi::class)
internal class LocalMediaDataSource(private val upstream: DataSource) : DataSource by upstream {
    private val buffer = ByteArray(64 * 1024)
    private var position = 0
    private var limit = 0
    private var local = false

    override fun open(dataSpec: DataSpec): Long {
        position = 0
        limit = 0
        local =
            when (dataSpec.uri.scheme) {
                "content",
                "file",
                null -> true
                else -> false
            }
        return upstream.open(dataSpec)
    }

    override fun read(target: ByteArray, offset: Int, length: Int): Int {
        if (!local) return upstream.read(target, offset, length)
        if (length == 0) return 0
        if (position == limit) {
            if (length >= buffer.size) return upstream.read(target, offset, length)
            val count = upstream.read(buffer, 0, buffer.size)
            if (count <= 0) return count
            position = 0
            limit = count
        }
        val count = minOf(length, limit - position)
        buffer.copyInto(target, offset, position, position + count)
        position += count
        return count
    }

    companion object {
        fun factory(context: Context): DataSource.Factory {
            val source = DefaultDataSource.Factory(context)
            return DataSource.Factory { LocalMediaDataSource(source.createDataSource()) }
        }
    }
}
