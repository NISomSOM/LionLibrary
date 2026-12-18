package com.singam.lionlibrary.data.repository

import com.singam.lionlibrary.data.local.db.dao.MediaDao
import com.singam.lionlibrary.data.local.db.entity.MediaEntity
import com.singam.lionlibrary.data.remote.api.TmdbCreditsApiService
import com.singam.lionlibrary.data.remote.dto.toTitleCredits
import com.singam.lionlibrary.domain.model.MediaType
import com.singam.lionlibrary.domain.repository.SettingsRepository
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import retrofit2.HttpException

class TmdbTitleCreditsRepository(
    private val api: TmdbCreditsApiService,
    private val settings: SettingsRepository,
    private val mediaDao: MediaDao,
) {
    suspend fun refreshCredits(media: MediaEntity) {
        val id = media.tmdbId?.takeIf { it > 0 && !media.isUnidentified } ?: return
        if (media.titleCreditsUpdatedAt.isFreshTitleMetadata()) return
        val key = settings.tmdbApiKey.first().trim()
        if (key.isEmpty()) return
        val isMovie = media.mediaType == MediaType.MOVIE.name
        val credits =
            try {
                if (isMovie) api.getMovieCredits(id, key).toTitleCredits()
                else api.getSeriesCredits(id, key).toTitleCredits()
            } catch (_: IOException) {
                return
            } catch (_: HttpException) {
                return
            } catch (_: SerializationException) {
                return
            }
        mediaDao.updateTitleCredits(
            id,
            isMovie,
            Json.encodeToString(credits),
            System.currentTimeMillis(),
        )
    }
}
