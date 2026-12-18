package com.singam.lionlibrary.data.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.singam.lionlibrary.data.local.db.dao.MediaDao
import com.singam.lionlibrary.domain.model.MediaType
import com.singam.lionlibrary.domain.repository.LetterboxdRepository
import com.singam.lionlibrary.domain.repository.TitleMetadataRefresh
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal const val TITLE_METADATA_MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000

internal fun Long?.isFreshTitleMetadata(): Boolean =
    this != null && System.currentTimeMillis() - this in 0L until TITLE_METADATA_MAX_AGE_MS

class RoomTitleMetadataRefresh(
    context: Context,
    private val media: MediaDao,
    private val credits: TmdbTitleCreditsRepository,
    private val letterboxd: LetterboxdRepository,
) : TitleMetadataRefresh {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val running = Mutex()
    private val priorities = linkedSetOf<Long>()
    private val wake = Channel<Unit>(Channel.CONFLATED)

    override fun prioritize(mediaIds: List<Long>) {
        if (mediaIds.isEmpty()) return
        synchronized(priorities) {
            val next = (mediaIds + priorities).distinct().take(MAX_PRIORITIES)
            priorities.clear()
            priorities.addAll(next)
        }
        wake.trySend(Unit)
    }

    override suspend fun runWhileActive(): Unit =
        withContext(Dispatchers.IO) {
            running.withLock {
                val backlog = ArrayDeque<Long>()
                val attempted = mutableSetOf<Long>()
                while (isActive) {
                    if (!isOnline()) {
                        delay(OFFLINE_CHECK_MS)
                        continue
                    }
                    val requested =
                        synchronized(priorities) {
                            priorities.firstOrNull()?.also(priorities::remove)
                        }
                    if (requested == null && backlog.isEmpty()) {
                        backlog.addAll(
                            media
                                .titlesNeedingMetadata(
                                    System.currentTimeMillis() - TITLE_METADATA_MAX_AGE_MS
                                )
                                .filterNot(attempted::contains)
                        )
                    }
                    val id = requested ?: backlog.removeFirstOrNull()
                    if (id == null) {
                        if (withTimeoutOrNull(RESCAN_INTERVAL_MS) { wake.receive() } == null) {
                            attempted.clear()
                        }
                    } else if (attempted.add(id) && refresh(id)) {
                        delay(REQUEST_SPACING_MS)
                    }
                }
            }
        }

    private suspend fun refresh(id: Long): Boolean {
        val title = media.getById(id) ?: return false
        if (title.isUnidentified || (title.tmdbId ?: 0) <= 0) return false
        val needsCredits = !title.titleCreditsUpdatedAt.isFreshTitleMetadata()
        val needsRating =
            title.mediaType == MediaType.MOVIE.name &&
                !title.letterboxdUpdatedAt.isFreshTitleMetadata()
        if (!needsCredits && !needsRating) return false
        coroutineScope {
            if (needsCredits) {
                launch { refreshProvider { credits.refreshCredits(title) } }
            }
            if (needsRating) {
                launch { refreshProvider { letterboxd.refreshRating(id) } }
            }
        }
        return true
    }

    private suspend fun refreshProvider(block: suspend () -> Unit) {
        try {
            withTimeoutOrNull(PROVIDER_TIMEOUT_MS) { block() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // This optional refresh leaves the current library record available.
        }
    }

    private fun isOnline(): Boolean {
        val manager = connectivity ?: return false
        return manager
            .getNetworkCapabilities(manager.activeNetwork)
            ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
    }

    private companion object {
        const val MAX_PRIORITIES = 30
        const val REQUEST_SPACING_MS = 500L
        const val PROVIDER_TIMEOUT_MS = 8_000L
        const val OFFLINE_CHECK_MS = 10_000L
        const val RESCAN_INTERVAL_MS = 120_000L
    }
}
