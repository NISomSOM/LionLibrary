package com.singam.lionlibrary.data.scanner

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.singam.lionlibrary.data.local.db.MediaDatabase
import com.singam.lionlibrary.data.local.db.dao.EpisodeFileLocation
import com.singam.lionlibrary.data.local.db.dao.MediaFileLocation
import com.singam.lionlibrary.data.local.db.dao.ScanMediaFile
import com.singam.lionlibrary.data.mapper.toEpisodeEntity
import com.singam.lionlibrary.data.mapper.toMediaEntity
import com.singam.lionlibrary.domain.model.MediaType
import com.singam.lionlibrary.testing.episode
import com.singam.lionlibrary.testing.media
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ScanFileQueriesTest {
    @Test
    fun scanRetainsLocalChoicesAndOnlyBackfillsNullFields() = runBlocking {
        val db =
            Room.inMemoryDatabaseBuilder(
                    ApplicationProvider.getApplicationContext(),
                    MediaDatabase::class.java,
                )
                .build()
        try {
            val raw =
                media(1, tmdbId = null, isUnidentified = true, isWatchlisted = true)
                    .copy(
                        addedAt = 123L,
                        preferredEngine = "LIBVLC",
                        externalSubtitlePath = "a.srt",
                    )
            val movie = media(2)
            val show = media(3, MediaType.TV_SHOW)
            db.mediaDao().insertAll(listOf(raw, movie, show).map { it.toMediaEntity() })
            val range = episode(10, show.id, 1, 1, end = 2)
            val subtitled = episode(11, show.id, 1, 3).copy(externalSubtitlePath = "")
            db.episodeDao().insertAll(listOf(range, subtitled).map { it.toEpisodeEntity() })

            val rawPath = requireNotNull(raw.filePath)
            val moviePath = requireNotNull(movie.filePath)
            assertEquals(
                setOf(MediaFileLocation(1, rawPath), MediaFileLocation(2, moviePath)),
                db.mediaDao().fileLocations().toSet(),
            )
            assertEquals(
                setOf(
                    EpisodeFileLocation(10, show.id, range.filePath),
                    EpisodeFileLocation(11, show.id, subtitled.filePath),
                ),
                db.episodeDao().fileLocations().toSet(),
            )
            val files = db.mediaDao().filesForScan()
            assertEquals(2, files.size)
            val index = ScanIndex(files, db.episodeDao().filesForScan())
            assertEquals(
                ScanMediaFile(1, rawPath, true, "a.srt"),
                index.media(rawPath),
            )
            assertFalse(requireNotNull(index.media(moviePath)).isUnidentified)
            assertEquals(
                EpisodeBackfill(null, "new.srt"),
                index.episodeBackfill(range.filePath, 8, "new.srt"),
            )
            // The DAO only fills SQL NULL. Even an empty but non-null path must be left alone.
            assertEquals(
                EpisodeBackfill(8, null),
                index.episodeBackfill(subtitled.filePath, 8, "new.srt"),
            )
            db.mediaDao().toggleWatchlist(raw.id)
            val match =
                raw.toMediaEntity()
                    .copy(
                        isUnidentified = false,
                        addedAt = 1000L,
                        preferredEngine = "EXOPLAYER",
                        externalSubtitlePath = null,
                    )
            db.storeScannedMovies(listOf(match))
            assertEquals(
                raw.toMediaEntity().copy(isWatchlisted = false, isUnidentified = false),
                db.mediaDao().getById(raw.id),
            )
            db.mediaDao().deleteById(raw.id)
            db.storeScannedMovies(listOf(match))
            assertEquals(null, db.mediaDao().getById(raw.id))
        } finally {
            db.close()
        }
    }
}
