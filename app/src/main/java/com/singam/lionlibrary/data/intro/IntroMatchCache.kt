package com.singam.lionlibrary.data.intro

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract.Document
import android.util.AtomicFile
import com.singam.lionlibrary.domain.model.IntroTheme
import com.singam.lionlibrary.domain.model.SkipSegment
import com.singam.lionlibrary.domain.model.SkipSegmentType
import com.singam.lionlibrary.domain.model.SkipSource
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/** Device-local derived data, separate from Room and excluded from backups. */
class IntroMatchCache(private val context: Context) {
    private val directory = File(context.noBackupFilesDir, "intro_matches")

    internal data class Identity(val key: String)

    internal data class Entry(val intro: SkipSegment?, val checkedAt: Long)

    internal fun identity(uri: Uri): Identity? {
        val metadata =
            when (uri.scheme) {
                "content" ->
                    context.contentResolver
                        .query(
                            uri,
                            arrayOf(Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED),
                            null,
                            null,
                            null,
                        )
                        ?.use { cursor ->
                            if (!cursor.moveToFirst()) return@use null
                            val size = cursor.getColumnIndex(Document.COLUMN_SIZE)
                            val modified = cursor.getColumnIndex(Document.COLUMN_LAST_MODIFIED)
                            if (size < 0 || modified < 0) null
                            else cursor.getLong(size) to cursor.getLong(modified)
                        }
                "file" ->
                    uri.path?.let { File(it).let { file -> file.length() to file.lastModified() } }
                else -> null
            } ?: return null
        if (metadata.first <= 0 || metadata.second <= 0) return null
        val hash =
            MessageDigest.getInstance("SHA-256")
                .digest("$uri\n${metadata.first}\n${metadata.second}".toByteArray())
        // A filesystem-safe, fixed-length key. The underlying media URI stays in Room.
        return Identity(hash.joinToString("") { "%02x".format(it) })
    }

    internal fun episode(id: Long, identity: Identity): Entry? =
        read("episode_$id") {
            if (readUTF() != identity.key) return@read null
            val checkedAt = readLong()
            val start = readLong()
            val end = readLong()
            Entry(
                if (start >= 0 && end > start)
                    SkipSegment(SkipSegmentType.INTRO, start, end, SkipSource.LOCAL_THEME)
                else null,
                checkedAt,
            )
        }

    internal fun saveEpisode(id: Long, identity: Identity, intro: SkipSegment?) =
        write("episode_$id") {
            writeUTF(identity.key)
            writeLong(System.currentTimeMillis())
            writeLong(intro?.startMs ?: -1)
            writeLong(intro?.endMs ?: -1)
        }

    internal fun theme(tmdbId: Int, season: Int): IntroTheme? =
        read("theme_${tmdbId}_$season") {
            val duration = readInt()
            val firstOffset = readInt()
            val first = readAnchor()
            val lastOffset = readInt()
            val last = readAnchor()
            if (
                duration in 10_000..240_000 &&
                    firstOffset >= 0 &&
                    lastOffset > firstOffset &&
                    firstOffset + first.size <= duration &&
                    lastOffset + last.size <= duration
            )
                IntroTheme(duration, firstOffset, first, lastOffset, last)
            else null
        }

    internal fun saveTheme(tmdbId: Int, season: Int, theme: IntroTheme) =
        write("theme_${tmdbId}_$season") {
            writeInt(theme.durationSamples)
            writeInt(theme.firstOffset)
            writeAnchor(theme.first)
            writeInt(theme.lastOffset)
            writeAnchor(theme.last)
        }

    internal fun recentlyCheckedSeason(
        tmdbId: Int,
        season: Int,
        signature: String,
        online: Boolean,
    ) =
        read("checked_${tmdbId}_$season") {
            readUTF() == signature && readBoolean() == online && isRecent(readLong())
        } == true

    internal fun saveSeasonCheck(tmdbId: Int, season: Int, signature: String, online: Boolean) =
        write("checked_${tmdbId}_$season") {
            writeUTF(signature)
            writeBoolean(online)
            writeLong(System.currentTimeMillis())
        }

    internal fun backfillComplete(): Boolean =
        read(BACKFILL_MARKER) { readBoolean() } == true

    internal fun markBackfillComplete() = write(BACKFILL_MARKER) { writeBoolean(true) }

    @Synchronized
    internal fun markBackfillPending() = AtomicFile(File(directory, BACKFILL_MARKER)).delete()

    internal fun isRecent(checkedAt: Long) =
        System.currentTimeMillis() - checkedAt in 0 until 7 * 24 * 60 * 60 * 1_000L

    private companion object {
        const val BACKFILL_MARKER = "backfill_complete"
    }

    private fun DataInputStream.readAnchor(): ShortArray {
        val size = readInt()
        if (size != 3_000) throw IOException("Invalid intro anchor size")
        return ShortArray(size) { readShort() }
    }

    private fun DataOutputStream.writeAnchor(samples: ShortArray) {
        writeInt(samples.size)
        samples.forEach { writeShort(it.toInt()) }
    }

    @Synchronized
    private fun <T> read(name: String, block: DataInputStream.() -> T): T? =
        try {
            AtomicFile(File(directory, name)).openRead().use { stream ->
                DataInputStream(stream.buffered()).block()
            }
        } catch (_: IOException) {
            null
        }

    @Synchronized
    private fun write(name: String, block: DataOutputStream.() -> Unit) {
        if (!directory.isDirectory && !directory.mkdirs()) return
        val file = AtomicFile(File(directory, name))
        val stream =
            try {
                file.startWrite()
            } catch (_: IOException) {
                return
            }
        try {
            val data = DataOutputStream(stream.buffered())
            data.block()
            data.flush()
            file.finishWrite(stream)
        } catch (_: IOException) {
            file.failWrite(stream)
        }
    }
}
