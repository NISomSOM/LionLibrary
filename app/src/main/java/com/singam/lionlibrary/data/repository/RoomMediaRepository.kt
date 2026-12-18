package com.singam.lionlibrary.data.repository

import com.singam.lionlibrary.data.local.db.dao.EpisodeDao
import com.singam.lionlibrary.data.local.db.dao.MediaDao
import com.singam.lionlibrary.data.local.db.dao.SeasonDao
import com.singam.lionlibrary.data.mapper.toEpisode
import com.singam.lionlibrary.data.mapper.toMediaItem
import com.singam.lionlibrary.data.mapper.toSeason
import com.singam.lionlibrary.domain.model.Episode
import com.singam.lionlibrary.domain.model.LibraryQuery
import com.singam.lionlibrary.domain.model.MediaFilter
import com.singam.lionlibrary.domain.model.MediaItem
import com.singam.lionlibrary.domain.model.MediaType
import com.singam.lionlibrary.domain.model.Season
import com.singam.lionlibrary.domain.model.documentKey
import com.singam.lionlibrary.domain.model.hasAnyGenre
import com.singam.lionlibrary.domain.model.isSingleFile
import com.singam.lionlibrary.domain.repository.MediaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

class RoomMediaRepository(
    private val mediaDao: MediaDao,
    private val seasonDao: SeasonDao,
    private val episodeDao: EpisodeDao,
) : MediaRepository {
    override fun browse(query: LibraryQuery): Flow<List<MediaItem>> {
        val escaped =
            query.text.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
        return mediaDao
            .browse(
                query.text.trim(),
                "%$escaped%",
                query.type.name,
                query.year,
                query.watch.name,
                query.sort.name,
                query.watchlistOnly,
            )
            // Several genres can be selected (any of them matches); filtering after the query
            // keeps its sort order.
            .map { items -> items.map { it.toMediaItem() }.filter { it.hasAnyGenre(query.genres) } }
            // A previous scan of the parent Movies tree can leave standalone rows for files
            // now on a show's Details page. Only hide aliases when that show is in this result,
            // so a watchlist or search matching just the standalone row still works.
            .combine(episodeDao.observeLocations().distinctUntilChanged()) { items, locations ->
                val shows = items.filter { !it.isSingleFile }.mapTo(hashSetOf()) { it.id }
                if (shows.isEmpty()) return@combine items
                val documents =
                    locations
                        .asSequence()
                        .filter { it.showId in shows }
                        .mapTo(hashSetOf()) { documentKey(it.filePath) }
                items.filterNot {
                    it.isUnidentified &&
                        it.filePath != null &&
                        documentKey(it.filePath) in documents
                }
            }
            .flowOn(Dispatchers.Default)
    }

    override suspend fun toggleWatchlist(id: Long) = mediaDao.toggleWatchlist(id)

    override fun getByType(type: MediaType): Flow<List<MediaItem>> {
        return mediaDao.getByType(type.name).map { entities -> entities.map { it.toMediaItem() } }
    }

    override fun search(query: String, filter: MediaFilter): Flow<List<MediaItem>> =
        browse(LibraryQuery(text = query, type = filter))

    override fun getRecentlyAdded(): Flow<List<MediaItem>> {
        return mediaDao.getRecentlyAdded().map { entities -> entities.map { it.toMediaItem() } }
    }

    override suspend fun getById(id: Long): MediaItem? {
        return mediaDao.getById(id)?.toMediaItem()
    }

    override fun observeById(id: Long): Flow<MediaItem?> =
        mediaDao
            .observeById(id)
            .map { it?.toMediaItem() }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)

    override fun getSeasonsForShow(showId: Long): Flow<List<Season>> {
        return seasonDao.getSeasonsForShow(showId).map { entities ->
            entities.map { it.toSeason() }
        }
    }

    override fun getEpisodesForSeason(showId: Long, seasonNumber: Int): Flow<List<Episode>> {
        return episodeDao.getEpisodesForSeason(showId, seasonNumber).map { entities ->
            entities.map { it.toEpisode() }
        }
    }

    override fun getAllEpisodesForShow(showId: Long): Flow<List<Episode>> {
        return episodeDao.getAllForShow(showId).map { entities -> entities.map { it.toEpisode() } }
    }

    override suspend fun getEpisodeById(episodeId: Long): Episode? {
        return episodeDao.getById(episodeId)?.toEpisode()
    }
}
