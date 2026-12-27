package com.singam.lionlibrary.domain.repository

import com.singam.lionlibrary.domain.model.*
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.flow.Flow

interface PlaybackRepository {
    suspend fun target(type: MediaType, id: Long): PlaybackTarget?

    suspend fun adjacent(target: PlaybackTarget, next: Boolean): PlaybackTarget?

    suspend fun supportsExoPlayback(target: PlaybackTarget): Boolean = false

    /** Null when storage does not report a size for the video. */
    suspend fun fileSizeBytes(target: PlaybackTarget): Long? = null

    /** Null when the file's video tracks could not be inspected. */
    suspend fun videoHasHdr(target: PlaybackTarget): Boolean? = null

    suspend fun localIntro(target: PlaybackTarget): SkipSegment? = null

    suspend fun progress(target: PlaybackTarget): WatchProgress?

    /** Every local episode of a show, in season and episode order. */
    fun episodes(showId: Long): Flow<List<Episode>>

    /** Watch progress of a show's episodes. */
    fun showProgress(showId: Long): Flow<List<WatchProgress>>

    /** App-lifetime FIFO: an exit write cannot overtake completion or an earlier episode. */
    fun save(snapshot: PlaybackSnapshot): Deferred<OperationResult<Unit, DataError>>
}
