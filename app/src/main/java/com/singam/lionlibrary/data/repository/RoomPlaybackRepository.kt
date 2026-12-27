package com.singam.lionlibrary.data.repository

import android.content.Context
import android.provider.OpenableColumns
import androidx.core.database.getLongOrNull
import androidx.core.net.toUri
import androidx.room.withTransaction
import com.singam.lionlibrary.data.intro.IntroMatchCache
import com.singam.lionlibrary.data.local.db.MediaDatabase
import com.singam.lionlibrary.data.local.db.dao.*
import com.singam.lionlibrary.data.local.db.entity.*
import com.singam.lionlibrary.data.mapper.toEpisode
import com.singam.lionlibrary.data.mapper.toWatchProgress
import com.singam.lionlibrary.data.scanner.CodecCapabilityChecker
import com.singam.lionlibrary.domain.model.*
import com.singam.lionlibrary.domain.repository.PlaybackRepository
import com.singam.lionlibrary.domain.usecase.OrderedProgressWriter
import java.io.File
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomPlaybackRepository(
    private val media: MediaDao,
    private val episodes: EpisodeDao,
    private val history: WatchProgressDao,
    private val database: MediaDatabase,
    private val introMatches: IntroMatchCache? = null,
    private val context: Context? = null,
) : PlaybackRepository {
    private val writer =
        OrderedProgressWriter(CoroutineScope(SupervisorJob() + Dispatchers.IO)) { snapshot ->
            val value = snapshot.toProgress()
            database.withTransaction {
                if (
                    media.getById(value.mediaId) == null ||
                        (value.episodeId != 0L &&
                            episodes.getById(value.episodeId)?.showId != value.mediaId)
                )
                    return@withTransaction
                history.upsert(
                    WatchProgressEntity(
                        value.mediaId,
                        value.episodeId,
                        value.progress,
                        value.lastPositionMs,
                        value.durationMs,
                        value.lastWatched,
                        value.completed,
                    )
                )
            }
            OperationResult.Success(Unit)
        }

    override suspend fun target(type: MediaType, id: Long): PlaybackTarget? {
        if (type == MediaType.MOVIE) {
            val item = media.getById(id) ?: return null
            return PlaybackTarget(
                item.id,
                0,
                MediaType.MOVIE,
                item.title,
                item.filePath,
                item.externalSubtitlePath,
                item.preferredEngine,
                year = item.year,
                logoPath = item.logoPath,
                overview = item.overview?.takeIf { it.isNotBlank() },
                preferJapaneseAudio =
                    item.genres?.split(',')?.any { it.trim().equals("Anime", ignoreCase = true) } ==
                        true,
                // Legacy raw rows stored as TV/anime also use this route; a show id is not a movie
                // id.
                tmdbId =
                    item.tmdbId.takeIf {
                        !item.isUnidentified && item.mediaType == MediaType.MOVIE.name
                    },
            )
        }
        val ep = episodes.getById(id) ?: return null
        return episodeTarget(ep)
    }

    private suspend fun episodeTarget(ep: EpisodeEntity): PlaybackTarget {
        val show = media.getById(ep.showId)
        return PlaybackTarget(
            ep.showId,
            ep.id,
            show?.mediaType?.let { MediaType.valueOf(it) } ?: MediaType.TV_SHOW,
            show?.title ?: ep.title.orEmpty(),
            ep.filePath,
            ep.externalSubtitlePath,
            ep.preferredEngine,
            season = ep.seasonNumber,
            episode = ep.episodeNumber,
            episodeEnd = ep.episodeEndNumber,
            episodeTitle = ep.title,
            logoPath = show?.logoPath,
            overview =
                ep.overview?.takeIf { it.isNotBlank() }
                    ?: show?.overview?.takeIf { it.isNotBlank() },
            tmdbId = show?.takeIf { !it.isUnidentified }?.tmdbId,
        )
    }

    override suspend fun adjacent(target: PlaybackTarget, next: Boolean): PlaybackTarget? {
        if (target.episodeId == 0L) return null
        val episode =
            if (next)
                episodes.getNextEpisode(
                    target.mediaId,
                    target.season ?: 0,
                    target.episodeEnd ?: target.episode ?: 0,
                )
            else
                episodes.getPreviousEpisode(target.mediaId, target.season ?: 0, target.episode ?: 0)
        return episode?.let { episodeTarget(it) }
    }

    override suspend fun supportsExoPlayback(target: PlaybackTarget): Boolean {
        val appContext = context ?: return false
        val path = target.filePath ?: return false
        return withContext(Dispatchers.IO) {
            CodecCapabilityChecker.supportsExoPlayback(appContext, path.toUri())
        }
    }

    override suspend fun fileSizeBytes(target: PlaybackTarget): Long? {
        val path = target.filePath ?: return null
        return withContext(Dispatchers.IO) {
            val uri = path.toUri()
            try {
                val size =
                    when (uri.scheme) {
                        "content" ->
                            context
                                ?.contentResolver
                                ?.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
                                ?.use { cursor ->
                                    val column = cursor.getColumnIndex(OpenableColumns.SIZE)
                                    if (column < 0 || !cursor.moveToFirst()) null
                                    else cursor.getLongOrNull(column)
                                }
                        "file" -> uri.path?.let { File(it).length() }
                        null -> File(path).length()
                        else -> null
                    }
                size?.takeIf { it > 0 }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
        }
    }

    override suspend fun videoHasHdr(target: PlaybackTarget): Boolean? {
        val appContext = context ?: return null
        val path = target.filePath ?: return null
        return withContext(Dispatchers.IO) {
            CodecCapabilityChecker.videoHasHdr(appContext, path.toUri())
        }
    }

    override suspend fun localIntro(target: PlaybackTarget): SkipSegment? {
        val cache = introMatches ?: return null
        if (
            target.episodeId == 0L ||
                target.episodeEnd != null ||
                (target.type != MediaType.TV_SHOW && target.type != MediaType.ANIME)
        )
            return null
        return withContext(Dispatchers.IO) {
            runCatching {
                target.filePath
                    ?.let { cache.identity(it.toUri()) }
                    ?.let { cache.episode(target.episodeId, it)?.intro }
            }
                .getOrNull()
        }
    }

    override suspend fun progress(target: PlaybackTarget) =
        history.getProgress(target.mediaId, target.episodeId)?.toWatchProgress()

    override fun episodes(showId: Long): Flow<List<Episode>> =
        episodes.getAllForShow(showId).map { list -> list.map { it.toEpisode() } }

    override fun showProgress(showId: Long): Flow<List<WatchProgress>> =
        history.getProgressForMedia(showId).map { list -> list.map { it.toWatchProgress() } }

    override fun save(snapshot: PlaybackSnapshot) = writer.submit(snapshot)
}
