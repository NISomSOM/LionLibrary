package com.singam.lionlibrary.data.repository

import android.util.AtomicFile
import com.singam.lionlibrary.data.remote.api.TmdbCreditsApiService
import com.singam.lionlibrary.data.remote.dto.toTitleCredits
import com.singam.lionlibrary.domain.model.TitleCredits
import com.singam.lionlibrary.domain.repository.SettingsRepository
import com.singam.lionlibrary.domain.repository.TitleCreditsRepository
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import retrofit2.HttpException

class TmdbTitleCreditsRepository(
    private val api: TmdbCreditsApiService,
    private val settings: SettingsRepository,
    private val json: Json,
    private val cacheDirectory: File,
) : TitleCreditsRepository {
    private val cacheLock = Mutex()
    private val refreshLocks = List(32) { Mutex() }

    override fun observeCredits(tmdbId: Int, isMovie: Boolean): Flow<TitleCredits?> = flow {
        val kind = if (isMovie) "movie" else "series"
        val cache = AtomicFile(File(cacheDirectory, "${kind}_$tmdbId.json"))
        val (cached, modified) = readCacheEntry(cache)
        emit(cached)
        if (cached != null && isFresh(modified)) return@flow

        val lockIndex = (tmdbId * 31 + isMovie.hashCode()).mod(refreshLocks.size)
        val refreshed =
            refreshLocks[lockIndex].withLock {
                // Home and Details can ask for the same title during navigation.
                val (latest, updatedAt) = readCacheEntry(cache)
                if (latest != null && isFresh(updatedAt)) return@withLock latest
                fetchCredits(tmdbId, isMovie)?.also { credits ->
                    cacheLock.withLock { writeCache(cache, credits) }
                }
            }
        if (refreshed != null && refreshed != cached) emit(refreshed)
    }
        .flowOn(Dispatchers.IO)

    private suspend fun fetchCredits(tmdbId: Int, isMovie: Boolean): TitleCredits? {
        val key = settings.tmdbApiKey.first()
        if (key.isBlank()) return null
        return try {
            if (isMovie) api.getMovieCredits(tmdbId, key).toTitleCredits()
            else api.getSeriesCredits(tmdbId, key).toTitleCredits()
        } catch (_: IOException) {
            null
        } catch (_: HttpException) {
            null
        } catch (_: SerializationException) {
            null
        }
    }

    private suspend fun readCacheEntry(cache: AtomicFile): Pair<TitleCredits?, Long> =
        cacheLock.withLock {
            readCache(cache) to cache.baseFile.lastModified()
        }

    private fun isFresh(modified: Long): Boolean =
        System.currentTimeMillis() - modified in 0L until FRESH_FOR_MS

    private fun readCache(cache: AtomicFile): TitleCredits? =
        try {
            json.decodeFromString<TitleCredits>(cache.readFully().decodeToString())
        } catch (_: IOException) {
            null
        } catch (_: SerializationException) {
            null
        }

    private fun writeCache(cache: AtomicFile, credits: TitleCredits) {
        try {
            val contents = json.encodeToString(credits).encodeToByteArray()
            val stream = cache.startWrite()
            var complete = false
            try {
                stream.write(contents)
                complete = true
            } finally {
                if (complete) cache.finishWrite(stream) else cache.failWrite(stream)
            }
        } catch (_: IOException) {
            // A cache write failure does not hide credits from the current page.
        }
    }

    private companion object {
        const val FRESH_FOR_MS = 7 * 24 * 60 * 60 * 1000L
    }
}
