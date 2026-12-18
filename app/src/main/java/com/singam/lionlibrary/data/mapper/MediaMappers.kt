package com.singam.lionlibrary.data.mapper

import com.singam.lionlibrary.data.local.db.entity.EpisodeEntity
import com.singam.lionlibrary.data.local.db.entity.JumpBackInEntity
import com.singam.lionlibrary.data.local.db.entity.MediaEntity
import com.singam.lionlibrary.data.local.db.entity.SeasonEntity
import com.singam.lionlibrary.data.local.db.entity.WatchProgressEntity
import com.singam.lionlibrary.data.remote.dto.MovieDetailsDto
import com.singam.lionlibrary.data.remote.dto.TvDetailsDto
import com.singam.lionlibrary.data.scanner.FileNameParser
import com.singam.lionlibrary.domain.model.Episode
import com.singam.lionlibrary.domain.model.JumpBackInItem
import com.singam.lionlibrary.domain.model.MediaItem
import com.singam.lionlibrary.domain.model.MediaType
import com.singam.lionlibrary.domain.model.Season
import com.singam.lionlibrary.domain.model.TitleCredits
import com.singam.lionlibrary.domain.model.WatchProgress
import com.singam.lionlibrary.domain.model.WatchProgressPolicy
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

fun TvDetailsDto.inferMediaType(): MediaType {
    val isAnimation = genres?.any { it.id == 16 } == true
    val isJapanese = originCountry?.contains("JP") == true || originalLanguage == "ja"
    return if (isAnimation && isJapanese) MediaType.ANIME else MediaType.TV_SHOW
}

// Stateless and immutable; reused so mapping does not recompile its patterns per row.
private val displayTitleParser = FileNameParser()

internal fun decodeTitleCredits(json: String): TitleCredits? =
    try {
        Json.decodeFromString<TitleCredits>(json)
    } catch (_: SerializationException) {
        null
    }

fun MediaEntity.toMediaItem(): MediaItem =
    MediaItem(
        id = id,
        tmdbId = tmdbId,
        title =
            if (isUnidentified)
                displayTitleParser.stripNoise(title).ifBlank {
                    title
                }
            else title,
        originalTitle = originalTitle,
        overview = overview,
        posterPath = posterPath,
        backdropPath = backdropPath,
        genres = storedGenresForDisplay(genres, mediaType),
        rating = rating,
        year = year,
        mediaType = MediaType.valueOf(mediaType),
        matchConfidence = matchConfidence,
        isUnidentified = isUnidentified,
        duration = duration,
        certification = certification,
        lastUpdated = lastUpdated,
        filePath = filePath,
        logoPath = logoPath,
        preferredEngine = preferredEngine,
        letterboxdRating = letterboxdRating,
        isWatchlisted = isWatchlisted,
        addedAt = addedAt,
        externalSubtitlePath = externalSubtitlePath,
        letterboxdUpdatedAt = letterboxdUpdatedAt,
        sourceShowTitle = sourceShowTitle,
        sourceSeason = sourceSeason,
        sourceEpisode = sourceEpisode,
        sourceEpisodeEnd = sourceEpisodeEnd,
        identificationFailure = identificationFailure,
        originalLanguage = originalLanguage,
        titleCredits = titleCreditsJson?.let(::decodeTitleCredits),
        titleCreditsUpdatedAt = titleCreditsUpdatedAt,
    )

fun MediaItem.toMediaEntity(): MediaEntity =
    MediaEntity(
        id = id,
        tmdbId = tmdbId,
        title = title,
        originalTitle = originalTitle,
        overview = overview,
        posterPath = posterPath,
        backdropPath = backdropPath,
        genres = genres,
        rating = rating,
        year = year,
        mediaType = mediaType.name,
        matchConfidence = matchConfidence,
        isUnidentified = isUnidentified,
        duration = duration,
        certification = certification,
        lastUpdated = lastUpdated,
        filePath = filePath,
        logoPath = logoPath,
        preferredEngine = preferredEngine,
        letterboxdRating = letterboxdRating,
        isWatchlisted = isWatchlisted,
        addedAt = addedAt,
        externalSubtitlePath = externalSubtitlePath,
        letterboxdUpdatedAt = letterboxdUpdatedAt,
        sourceShowTitle = sourceShowTitle,
        sourceSeason = sourceSeason,
        sourceEpisode = sourceEpisode,
        sourceEpisodeEnd = sourceEpisodeEnd,
        identificationFailure = identificationFailure,
        originalLanguage = originalLanguage,
        titleCreditsJson = titleCredits?.let { Json.encodeToString(it) },
        titleCreditsUpdatedAt = titleCreditsUpdatedAt,
    )

fun EpisodeEntity.toEpisode(): Episode =
    Episode(
        id = id,
        showId = showId,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        title = title,
        overview = overview,
        runtime = runtime,
        airDate = airDate,
        thumbnailPath = thumbnailPath,
        filePath = filePath,
        preferredEngine = preferredEngine,
        episodeEndNumber = episodeEndNumber,
        externalSubtitlePath = externalSubtitlePath,
    )

fun Episode.toEpisodeEntity(): EpisodeEntity =
    EpisodeEntity(
        id = id,
        showId = showId,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        title = title,
        overview = overview,
        runtime = runtime,
        airDate = airDate,
        thumbnailPath = thumbnailPath,
        filePath = filePath,
        preferredEngine = preferredEngine,
        episodeEndNumber = episodeEndNumber,
        externalSubtitlePath = externalSubtitlePath,
    )

fun SeasonEntity.toSeason(): Season =
    Season(
        id = id,
        showId = showId,
        seasonNumber = seasonNumber,
        name = name,
        posterPath = posterPath,
    )

fun Season.toSeasonEntity(): SeasonEntity =
    SeasonEntity(
        id = id,
        showId = showId,
        seasonNumber = seasonNumber,
        name = name,
        posterPath = posterPath,
    )

fun WatchProgressEntity.toWatchProgress(): WatchProgress =
    WatchProgress(
        mediaId = mediaId,
        episodeId = episodeId,
        progress = progress,
        lastPositionMs = lastPositionMs,
        durationMs = durationMs,
        lastWatched = lastWatched,
        completed = completed,
    )

fun JumpBackInEntity.toJumpBackInItem(): JumpBackInItem =
    JumpBackInItem(
        mediaId = mediaId,
        mediaType =
            if (episodeId == null && filePath != null) MediaType.MOVIE
            else MediaType.valueOf(mediaType),
        mediaTitle = mediaTitle,
        posterPath = posterPath,
        backdropPath = backdropPath,
        episodeId = episodeId,
        episodeTitle = episodeTitle,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        thumbnailPath = thumbnailPath,
        progress =
            WatchProgressPolicy.thumbnailFraction(
                lastPositionMs,
                durationMs,
                progress,
                episodeRuntime.takeIf { episodeEndNumber == null },
            ),
        filePath = filePath,
        lastWatched = lastWatched,
        durationMs = durationMs,
        positionMs = lastPositionMs,
    )

fun MovieDetailsDto.libraryGenres(): List<String> {
    val isAnimation = genres?.any { it.id == 16 } == true
    val isJapanese = originCountry?.contains("JP") == true || originalLanguage == "ja"
    val isAnime = isAnimation && isJapanese

    return animeAwareGenres(genres?.map { it.name }.orEmpty(), isAnime)
}

private const val ANIME_GENRE = "Anime"
private const val ANIMATION_GENRE = "Animation"

/**
 * Anime keeps its other genres but swaps Animation for Anime, so anime never lands on the Animation
 * shelf or filter. Western animation keeps Animation.
 */
internal fun animeAwareGenres(genres: List<String>, isAnime: Boolean): List<String> {
    if (!isAnime) return genres
    val kept = genres.filterNot { it.trim().equals(ANIMATION_GENRE, ignoreCase = true) }
    return if (kept.any { it.trim().equals(ANIME_GENRE, ignoreCase = true) }) kept
    else kept + ANIME_GENRE
}

/**
 * Rows saved before anime dropped Animation still say "Animation,..."; they are corrected on read
 * (an ANIME series, or a film carrying the Anime marker), so no migration or rescan is needed.
 */
internal fun storedGenresForDisplay(genres: String?, mediaType: String): String? {
    if (genres.isNullOrBlank()) return genres
    val list = genres.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    val isAnime =
        mediaType == MediaType.ANIME.name || list.any { it.equals(ANIME_GENRE, ignoreCase = true) }
    if (!isAnime || list.none { it.equals(ANIMATION_GENRE, ignoreCase = true) }) return genres
    return animeAwareGenres(list, isAnime = true).joinToString(",")
}

fun MovieDetailsDto.toMediaEntity(
    mediaType: MediaType,
    confidence: Float,
    posterLocalPath: String?,
    backdropLocalPath: String?,
    filePath: String? = null,
    preferredEngine: String = "EXOPLAYER",
): MediaEntity {
    val finalGenres = libraryGenres()

    return MediaEntity(
        tmdbId = id,
        title = title,
        originalTitle = originalTitle,
        overview = overview,
        posterPath = posterLocalPath,
        backdropPath = backdropLocalPath,
        genres = if (finalGenres.isEmpty()) null else finalGenres.joinToString(","),
        rating = voteAverage,
        year = releaseDate?.take(4)?.toIntOrNull(),
        mediaType = mediaType.name,
        matchConfidence = confidence,
        isUnidentified = false,
        duration = runtime,
        certification =
            releaseDates
                ?.results
                ?.find { it.iso31661 == "US" }
                ?.releaseDates
                ?.firstOrNull { !it.certification.isNullOrBlank() }
                ?.certification,
        lastUpdated = System.currentTimeMillis(),
        filePath = filePath,
        preferredEngine = preferredEngine,
        originalLanguage = originalLanguage.orEmpty(),
    )
}

fun TvDetailsDto.toMediaEntity(
    mediaType: MediaType,
    confidence: Float,
    posterLocalPath: String?,
    backdropLocalPath: String?,
    preferredEngine: String = "EXOPLAYER",
): MediaEntity =
    MediaEntity(
        tmdbId = id,
        title = name,
        originalTitle = originalName,
        overview = overview,
        posterPath = posterLocalPath,
        backdropPath = backdropLocalPath,
        genres =
            genres
                ?.map { it.name }
                ?.let { animeAwareGenres(it, isAnime = mediaType == MediaType.ANIME) }
                ?.joinToString(","),
        rating = voteAverage,
        year = firstAirDate?.take(4)?.toIntOrNull(),
        mediaType = mediaType.name,
        matchConfidence = confidence,
        isUnidentified = false,
        duration = episodeRunTime?.firstOrNull(),
        certification = contentRatings?.results?.find { it.iso31661 == "US" }?.rating,
        lastUpdated = System.currentTimeMillis(),
        logoPath = null,
        preferredEngine = preferredEngine,
        originalLanguage = originalLanguage.orEmpty(),
    )
