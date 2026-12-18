package com.singam.lionlibrary.data

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import com.singam.lionlibrary.data.local.db.*
import java.util.UUID
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class DatabaseMigrationTest {
    @get:Rule
    val helper =
        MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(),
            MediaDatabase::class.java,
            emptyList(),
            FrameworkSQLiteOpenHelperFactory(),
        )

    @Test
    fun populatedUpgradesPreserveEverySupportedSchema() {
        for (version in 6..15) {
            val name = "migration-$version"
            helper.createDatabase(name, version).apply {
                execSQL(
                    "INSERT INTO media (id,title,mediaType,matchConfidence,isUnidentified,lastUpdated" +
                        (if (version >= 10) ",preferredEngine" else "") +
                        (if (version >= 13) ",addedAt" else "") +
                        ") VALUES (42,'Preserved show','TV_SHOW',1,0,123" +
                        (if (version >= 10) ",'LIBVLC'" else "") +
                        (if (version >= 13) ",123" else "") +
                        ")"
                )
                execSQL(
                    "INSERT INTO seasons(id,showId,seasonNumber,name) VALUES(51,42,1,'Season 1')"
                )
                execSQL(
                    "INSERT INTO episodes(id,showId,seasonNumber,episodeNumber,filePath" +
                        (if (version >= 10) ",preferredEngine" else "") +
                        (if (version >= 13) ",episodeEndNumber" else "") +
                        ") VALUES(61,42,1,1,'content://fixture/episode'" +
                        (if (version >= 10) ",'LIBVLC'" else "") +
                        (if (version >= 13) ",2" else "") +
                        ")"
                )
                if (version >= 14)
                    execSQL(
                        "UPDATE media SET originalLanguage='ja', isWatchlisted=1, letterboxdRating=4.1 WHERE id=42"
                    )
                execSQL(
                    "INSERT INTO watch_progress(mediaId,episodeId,progress,lastPositionMs,durationMs,lastWatched,completed" +
                        (if (version >= 11) ",isHidden" else "") +
                        ") VALUES(42,61,0.5,500,1000,123,0" +
                        (if (version >= 11) ",1" else "") +
                        ")"
                )
                close()
            }
            helper.runMigrationsAndValidate(name, 16, true, *DatabaseMigrations.all).apply {
                query(
                        "SELECT id,addedAt,isWatchlisted,originalLanguage,letterboxdRating,titleCreditsJson FROM media"
                    )
                    .use {
                        assertTrue(it.moveToFirst())
                        assertEquals(42L, it.getLong(0))
                        assertEquals(123L, it.getLong(1))
                        if (version >= 14) {
                            assertEquals(1, it.getInt(2))
                            assertEquals("ja", it.getString(3))
                            assertEquals(4.1f, it.getFloat(4), .01f)
                        } else {
                            assertEquals(0, it.getInt(2))
                            // Unknown until the next metadata refresh fetches it.
                            assertTrue(it.isNull(3))
                        }
                        assertTrue(it.isNull(5))
                    }
                query("SELECT episodeEndNumber FROM episodes WHERE id=61").use {
                    assertTrue(it.moveToFirst())
                    if (version >= 13) assertEquals(2, it.getInt(0)) else assertTrue(it.isNull(0))
                }
                query(
                        "SELECT name FROM sqlite_master WHERE type='index' AND " +
                            "name='index_episodes_showId_seasonNumber_episodeNumber'"
                    )
                    .use { assertTrue(it.moveToFirst()) }
                query("SELECT id,showId,preferredEngine FROM episodes").use {
                    assertTrue(it.moveToFirst())
                    assertEquals(61L, it.getLong(0))
                    assertEquals(42L, it.getLong(1))
                    assertEquals(if (version >= 10) "LIBVLC" else "EXOPLAYER", it.getString(2))
                }
                query("SELECT episodeId,lastPositionMs FROM watch_progress").use {
                    assertTrue(it.moveToFirst())
                    assertEquals(61L, it.getLong(0))
                    assertEquals(500L, it.getLong(1))
                }
                query("PRAGMA foreign_key_check").use { assertFalse(it.moveToFirst()) }
                close()
            }
        }
    }

    @Test
    fun legacyCreditsAreImportedBeforeTheFirstReadAndMovieAndSeriesIdsStaySeparate() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = context.cacheDir.resolve("migration-credits-${UUID.randomUUID()}")
        check(directory.mkdirs())
        try {
            val movie = """{"leadNames":["Movie Director"],"cast":[]}"""
            val series = """{"leadNames":["Series Creator"],"cast":[]}"""
            directory.resolve("movie_42.json").writeText(movie)
            directory.resolve("series_42.json").writeText(series)
            directory.resolve("movie_43.json").writeText("broken")
            val name = "migration-legacy-credits"
            helper.createDatabase(name, 15).use { db ->
                db.execSQL(
                    """
                    INSERT INTO media(id,tmdbId,title,mediaType,matchConfidence,isUnidentified,lastUpdated,preferredEngine)
                    VALUES (1,42,'Movie','MOVIE',1,0,123,'EXOPLAYER'),
                           (2,42,'TV series','TV_SHOW',1,0,123,'EXOPLAYER'),
                           (3,42,'Unidentified','MOVIE',1,1,123,'EXOPLAYER'),
                           (4,43,'Corrupt legacy file','MOVIE',1,0,123,'EXOPLAYER')
                    """
                )
            }
            helper
                .runMigrationsAndValidate(
                    name,
                    16,
                    true,
                    *DatabaseMigrations.withLegacyCredits(directory),
                )
                .use { db ->
                    db.query(
                            "SELECT titleCreditsJson, titleCreditsUpdatedAt FROM media ORDER BY id"
                        )
                        .use {
                            assertTrue(it.moveToNext())
                            assertEquals(movie, it.getString(0))
                            assertTrue(it.getLong(1) > 0)
                            assertTrue(it.moveToNext())
                            assertEquals(series, it.getString(0))
                            assertTrue(it.moveToNext())
                            assertTrue(it.isNull(0))
                            assertTrue(it.moveToNext())
                            assertTrue(it.isNull(0))
                        }
                }
        } finally {
            directory.deleteRecursively()
        }
    }
}
