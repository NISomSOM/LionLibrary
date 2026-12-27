package com.singam.lionlibrary.data.local.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.singam.lionlibrary.data.local.db.entity.MediaEntity
import kotlinx.coroutines.flow.Flow

data class MediaFileLocation(val id: Long, val filePath: String)

data class RawEpisodeMatch(
    val rawId: Long,
    val isWatchlisted: Boolean,
    val showId: Long,
    val episodeId: Long,
)

data class ScanMediaFile(
    val id: Long,
    val filePath: String,
    val isUnidentified: Boolean,
    val externalSubtitlePath: String?,
)

@Dao
interface MediaDao {
    @Query("SELECT id, filePath FROM media WHERE filePath IS NOT NULL")
    suspend fun fileLocations(): List<MediaFileLocation>

    @Query(
        """
        SELECT id, filePath, isUnidentified, externalSubtitlePath
        FROM media WHERE filePath IS NOT NULL
        """
    )
    suspend fun filesForScan(): List<ScanMediaFile>

    @Query("SELECT * FROM media ORDER BY title") fun getAll(): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media WHERE mediaType = :type AND isUnidentified = 0 ORDER BY title ASC")
    fun getByType(type: String): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media WHERE id = :id") suspend fun getById(id: Long): MediaEntity?

    @Query("SELECT * FROM media WHERE id = :id") fun observeById(id: Long): Flow<MediaEntity?>

    @Query("SELECT * FROM media WHERE tmdbId = :tmdbId AND mediaType != 'MOVIE' LIMIT 1")
    suspend fun getTvByTmdbId(tmdbId: Int): MediaEntity?

    @Update suspend fun update(media: MediaEntity)

    @Query(
        "UPDATE media SET posterPath=COALESCE(:poster,posterPath), backdropPath=COALESCE(:backdrop,backdropPath), logoPath=COALESCE(:logo,logoPath) WHERE id=:id"
    )
    suspend fun updateArtwork(id: Long, poster: String?, backdrop: String?, logo: String?)

    @Query("UPDATE media SET originalLanguage = :language WHERE id = :id")
    suspend fun updateOriginalLanguage(id: Long, language: String)

    @Query("UPDATE media SET isWatchlisted = NOT isWatchlisted WHERE id = :id")
    suspend fun toggleWatchlist(id: Long)

    @Query("DELETE FROM media WHERE id = :id") suspend fun deleteById(id: Long)

    /** Raw "local file" rows for these files (one query per scanner write batch). */
    @Query("SELECT * FROM media WHERE isUnidentified = 1 AND filePath IN (:paths)")
    suspend fun getUnidentifiedByFilePaths(paths: List<String>): List<MediaEntity>

    @Query(
        """
        SELECT m.id AS rawId, m.isWatchlisted, e.showId, e.id AS episodeId
        FROM media m JOIN episodes e ON m.filePath = e.filePath
        WHERE m.isUnidentified = 1 AND m.filePath IN (:paths)
        """
    )
    suspend fun rawEpisodeMatches(paths: List<String>): List<RawEpisodeMatch>

    /** Unidentified rows whose file is also an episode row: duplicates from older scans. */
    @Query(
        "SELECT * FROM media WHERE isUnidentified = 1 AND filePath IN (SELECT filePath FROM episodes)"
    )
    suspend fun getUnidentifiedEpisodeDuplicates(): List<MediaEntity>

    @Query("UPDATE media SET isWatchlisted = 1 WHERE id = :id") suspend fun addToWatchlist(id: Long)

    /** Attaches a sidecar found after the first scan; never replaces an existing one. */
    @Query(
        "UPDATE media SET externalSubtitlePath = :subtitle WHERE filePath = :path AND externalSubtitlePath IS NULL"
    )
    suspend fun fillMissingSubtitle(path: String, subtitle: String)

    @Query(
        """
        SELECT m.* FROM media m WHERE (m.isUnidentified = 0 OR m.filePath IS NOT NULL)
        AND (:text = '' OR m.title LIKE :pattern ESCAPE '\' OR m.originalTitle LIKE :pattern ESCAPE '\'
             OR m.sourceShowTitle LIKE :pattern ESCAPE '\'
             OR m.overview LIKE :pattern ESCAPE '\' OR m.genres LIKE :pattern ESCAPE '\')
        AND (:type = 'ALL' OR (:type = 'MOVIES' AND m.mediaType = 'MOVIE')
             OR (:type = 'TV_SHOWS' AND m.mediaType = 'TV_SHOW')
             OR (:type = 'ANIME' AND (m.mediaType = 'ANIME' OR (m.mediaType = 'MOVIE' AND m.genres LIKE '%Anime%'))))
        AND (:year IS NULL OR m.year = :year)
        AND (:watchlist = 0 OR m.isWatchlisted = 1)
        AND (:watch = 'ALL'
             OR (:watch = 'WATCHED' AND ((m.mediaType = 'MOVIE' OR m.isUnidentified = 1)
                 AND EXISTS (SELECT 1 FROM watch_progress w WHERE w.mediaId=m.id AND w.episodeId=0 AND w.completed=1)
                 OR m.mediaType != 'MOVIE' AND m.isUnidentified = 0 AND EXISTS (SELECT 1 FROM episodes e WHERE e.showId=m.id)
                 AND NOT EXISTS (SELECT 1 FROM episodes e WHERE e.showId=m.id AND NOT EXISTS
                    (SELECT 1 FROM watch_progress w WHERE w.mediaId=m.id AND w.episodeId=e.id AND w.completed=1))))
             OR (:watch = 'UNWATCHED' AND NOT EXISTS (SELECT 1 FROM watch_progress w WHERE w.mediaId=m.id AND (w.completed=1 OR w.lastPositionMs>0)))
             OR (:watch = 'IN_PROGRESS' AND (
                EXISTS (SELECT 1 FROM watch_progress w WHERE w.mediaId=m.id AND w.completed=0 AND w.lastPositionMs>0)
                OR m.mediaType != 'MOVIE' AND m.isUnidentified = 0 AND EXISTS (SELECT 1 FROM watch_progress w WHERE w.mediaId=m.id AND w.completed=1)
                AND EXISTS (SELECT 1 FROM episodes e WHERE e.showId=m.id AND NOT EXISTS
                    (SELECT 1 FROM watch_progress w WHERE w.mediaId=m.id AND w.episodeId=e.id AND w.completed=1)))))
        ORDER BY CASE WHEN :sort = 'TITLE_ASC' THEN m.title END COLLATE NOCASE ASC,
                 CASE WHEN :sort = 'TITLE_DESC' THEN m.title END COLLATE NOCASE DESC,
                 CASE WHEN :sort = 'RECENT' THEN COALESCE(NULLIF(m.addedAt, 0),m.lastUpdated) END DESC,
                 CASE WHEN :sort = 'YEAR' THEN m.year END DESC,
                 CASE WHEN :sort = 'RATING' THEN m.rating END DESC,
                 m.title COLLATE NOCASE ASC, m.id ASC
    """
    )
    fun browse(
        text: String,
        pattern: String,
        type: String,
        year: Int?,
        watch: String,
        sort: String,
        watchlist: Boolean,
    ): Flow<List<MediaEntity>>

    @Upsert suspend fun insert(media: MediaEntity): Long

    @Upsert suspend fun insertAll(items: List<MediaEntity>)

    @Query(
        "SELECT * FROM media WHERE isUnidentified = 0 ORDER BY COALESCE(NULLIF(addedAt,0),lastUpdated) DESC, id ASC LIMIT 20"
    )
    fun getRecentlyAdded(): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media WHERE filePath = :filePath LIMIT 1")
    suspend fun getByFilePath(filePath: String): MediaEntity?

    @Query(
        """
        UPDATE media SET letterboxdRating = :rating, letterboxdUpdatedAt = :updatedAt
        WHERE tmdbId = :tmdbId AND mediaType = 'MOVIE' AND isUnidentified = 0
        AND (letterboxdUpdatedAt IS NULL OR letterboxdUpdatedAt < :updatedAt)
        """
    )
    suspend fun updateLetterboxdRating(tmdbId: Int, rating: Float?, updatedAt: Long)

    @Query(
        """
        UPDATE media SET titleCreditsJson = :credits, titleCreditsUpdatedAt = :updatedAt
        WHERE tmdbId = :tmdbId AND (mediaType = 'MOVIE') = :isMovie AND isUnidentified = 0
        AND (titleCreditsUpdatedAt IS NULL OR titleCreditsUpdatedAt < :updatedAt)
        """
    )
    suspend fun updateTitleCredits(tmdbId: Int, isMovie: Boolean, credits: String, updatedAt: Long)

    @Query(
        """
        SELECT id FROM media
        WHERE isUnidentified = 0 AND tmdbId > 0
        AND (titleCreditsUpdatedAt IS NULL OR titleCreditsUpdatedAt <= :staleBefore
             OR (mediaType = 'MOVIE' AND (letterboxdUpdatedAt IS NULL OR letterboxdUpdatedAt <= :staleBefore)))
        ORDER BY (titleCreditsUpdatedAt IS NOT NULL), addedAt DESC, id
        """
    )
    suspend fun titlesNeedingMetadata(staleBefore: Long): List<Long>
}
