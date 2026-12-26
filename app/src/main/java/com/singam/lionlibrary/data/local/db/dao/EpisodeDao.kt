package com.singam.lionlibrary.data.local.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.singam.lionlibrary.data.local.db.entity.EpisodeEntity
import kotlinx.coroutines.flow.Flow

data class IntroEpisodeFile(
    val id: Long,
    val tmdbId: Int,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val filePath: String,
)

data class EpisodeLocation(val showId: Long, val filePath: String)

data class EpisodeFileLocation(val id: Long, val showId: Long, val filePath: String)

data class ScanEpisodeFile(val filePath: String, val hasRange: Boolean, val hasSubtitle: Boolean)

@Dao
interface EpisodeDao {
    @Query("SELECT id, showId, filePath FROM episodes")
    suspend fun fileLocations(): List<EpisodeFileLocation>

    @Query(
        """
        SELECT filePath, episodeEndNumber IS NOT NULL AS hasRange,
               externalSubtitlePath IS NOT NULL AS hasSubtitle
        FROM episodes
        """
    )
    suspend fun filesForScan(): List<ScanEpisodeFile>

    @Query(
        """
        SELECT e.id, m.tmdbId, e.seasonNumber, e.episodeNumber, e.filePath
        FROM episodes e JOIN media m ON m.id = e.showId
        LEFT JOIN (
            SELECT mediaId, MAX(lastWatched) AS latest FROM watch_progress GROUP BY mediaId
        ) w ON w.mediaId = m.id
        WHERE m.mediaType IN ('TV_SHOW', 'ANIME') AND m.tmdbId > 0 AND m.isUnidentified = 0
          AND e.seasonNumber > 0 AND e.episodeEndNumber IS NULL
        ORDER BY COALESCE(w.latest, 0) DESC, m.id, e.seasonNumber, e.episodeNumber
        """
    )
    suspend fun introCandidates(): List<IntroEpisodeFile>

    @Query("SELECT showId, filePath FROM episodes")
    fun observeLocations(): Flow<List<EpisodeLocation>>

    @Query("DELETE FROM episodes WHERE id=:id") suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM episodes WHERE showId=:showId")
    suspend fun countForShow(showId: Long): Int

    @Query("UPDATE episodes SET thumbnailPath=:path WHERE id=:id")
    suspend fun updateArtwork(id: Long, path: String)

    @Query(
        "UPDATE episodes SET episodeEndNumber=:end WHERE filePath=:path AND episodeEndNumber IS NULL"
    )
    suspend fun updateRange(path: String, end: Int)

    /** Attaches a sidecar found after the first scan; never replaces an existing one. */
    @Query(
        "UPDATE episodes SET externalSubtitlePath = :subtitle WHERE filePath = :path AND externalSubtitlePath IS NULL"
    )
    suspend fun fillMissingSubtitle(path: String, subtitle: String)

    @Query("SELECT * FROM episodes") suspend fun getAll(): List<EpisodeEntity>

    @Query(
        """
        SELECT * FROM episodes 
        WHERE showId = :showId AND seasonNumber = :seasonNumber 
        ORDER BY episodeNumber ASC
        """
    )
    fun getEpisodesForSeason(showId: Long, seasonNumber: Int): Flow<List<EpisodeEntity>>

    @Query("SELECT * FROM episodes WHERE id = :id") suspend fun getById(id: Long): EpisodeEntity?

    @Query("SELECT * FROM episodes WHERE filePath = :filePath LIMIT 1")
    suspend fun getByFilePath(filePath: String): EpisodeEntity?

    @Upsert suspend fun insert(episode: EpisodeEntity): Long

    @Upsert suspend fun insertAll(items: List<EpisodeEntity>)

    @Query("SELECT * FROM episodes WHERE showId = :showId ORDER BY seasonNumber, episodeNumber")
    fun getAllForShow(showId: Long): Flow<List<EpisodeEntity>>

    /** Every episode of the given shows, for in-memory next-up selection (one query). */
    @Query("SELECT * FROM episodes WHERE showId IN (:showIds)")
    suspend fun getForShows(showIds: List<Long>): List<EpisodeEntity>

    @Query(
        """
        SELECT * FROM episodes WHERE showId = :showId AND
        (seasonNumber > :season OR (seasonNumber = :season AND episodeNumber > :episode))
        ORDER BY seasonNumber ASC, episodeNumber ASC LIMIT 1
    """
    )
    suspend fun getNextEpisode(showId: Long, season: Int, episode: Int): EpisodeEntity?

    @Query(
        """
        SELECT * FROM episodes WHERE showId = :showId AND
        (seasonNumber < :season OR (seasonNumber = :season AND episodeNumber < :episode))
        ORDER BY seasonNumber DESC, episodeNumber DESC LIMIT 1
    """
    )
    suspend fun getPreviousEpisode(showId: Long, season: Int, episode: Int): EpisodeEntity?
}
