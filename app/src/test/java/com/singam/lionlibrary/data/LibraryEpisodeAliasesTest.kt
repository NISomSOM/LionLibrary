package com.singam.lionlibrary.data

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.singam.lionlibrary.data.local.db.MediaDatabase
import com.singam.lionlibrary.data.mapper.toEpisodeEntity
import com.singam.lionlibrary.data.mapper.toMediaEntity
import com.singam.lionlibrary.data.repository.RoomMediaRepository
import com.singam.lionlibrary.domain.model.LibraryQuery
import com.singam.lionlibrary.domain.model.MediaType
import com.singam.lionlibrary.testing.episode
import com.singam.lionlibrary.testing.media
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class LibraryEpisodeAliasesTest {
    @Test
    fun nestedShowFilesAppearOnlyUnderTheirSeriesIncludingUnnumberedExtras() = runBlocking {
        val db =
            Room.inMemoryDatabaseBuilder(
                    ApplicationProvider.getApplicationContext(),
                    MediaDatabase::class.java,
                )
                .build()
        try {
            val repo = RoomMediaRepository(db.mediaDao(), db.seasonDao(), db.episodeDao())
            val show = media(1, MediaType.ANIME, "Samurai Champloo")
            db.mediaDao().insert(show.toMediaEntity())
            val root = "content://storage/tree/disk"
            val names =
                listOf("Samurai Champloo NCOP Battlecry", "Samurai Champloo S01E02 Redeye Reprisal")
            names.forEachIndexed { index, name ->
                val suffix = "/document/disk%2FShows%2Ffile$index.mkv"
                db.mediaDao()
                    .insert(
                        media(
                                index + 2L,
                                title = name,
                                tmdbId = null,
                                isUnidentified = true,
                                filePath = root + suffix,
                                isWatchlisted = index == 0,
                            )
                            .toMediaEntity()
                    )
                db.episodeDao()
                    .insert(
                        episode(10L + index, show.id, index, index + 1)
                            .copy(filePath = "$root%2FShows$suffix")
                            .toEpisodeEntity()
                    )
            }
            suspend fun ids(query: LibraryQuery) = repo.browse(query).first().map { it.id }
            assertEquals(listOf(1L), ids(LibraryQuery()))
            assertEquals(listOf(1L), ids(LibraryQuery(text = "Samurai")))
            assertEquals(listOf(2L), ids(LibraryQuery(watchlistOnly = true)))
            db.episodeDao().deleteById(10)
            assertEquals(listOf(1L, 2L), ids(LibraryQuery()))
        } finally {
            db.close()
        }
    }
}
