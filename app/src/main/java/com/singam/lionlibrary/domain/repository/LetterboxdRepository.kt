package com.singam.lionlibrary.domain.repository

interface LetterboxdRepository {

    suspend fun refreshRating(mediaId: Long)

    fun filmUrl(tmdbId: Int): String
}
