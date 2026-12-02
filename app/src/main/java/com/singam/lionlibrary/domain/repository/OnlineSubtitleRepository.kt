package com.singam.lionlibrary.domain.repository

import com.singam.lionlibrary.domain.model.PlaybackTarget
import kotlinx.coroutines.flow.Flow

data class OnlineSubtitle(
    val path: String,
    val release: String,
    val language: String,
    val hearingImpaired: Boolean,
    val fileName: String? = null,
)

data class LocalSubtitle(val uri: String, val name: String, val label: String = name)

data class SubtitleWriteFolder(val uri: String, val name: String)

enum class SubtitleError {
    API_KEY,
    RATE_LIMIT,
    NETWORK,
    DOWNLOAD,
    STORAGE,
    FOLDER_SELECTION,
}

class SubtitleException(val error: SubtitleError) : Exception()

interface OnlineSubtitleRepository {
    val apiKeyConfigured: Flow<Boolean>

    suspend fun hasApiKey(): Boolean

    suspend fun setApiKey(value: String)

    suspend fun search(
        target: PlaybackTarget,
        query: String,
        language: String,
    ): List<OnlineSubtitle>

    suspend fun saved(target: PlaybackTarget): List<LocalSubtitle>

    suspend fun folderRequiringWriteAccess(target: PlaybackTarget): SubtitleWriteFolder?

    suspend fun grantWriteAccess(target: PlaybackTarget, chosenTree: String)

    suspend fun download(target: PlaybackTarget, result: OnlineSubtitle): LocalSubtitle
}
