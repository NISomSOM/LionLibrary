package com.singam.lionlibrary.domain.repository

import com.singam.lionlibrary.domain.model.MediaItem

interface TitleRatingLinks {
    suspend fun url(media: MediaItem, site: TitleRatingSite): String
}

enum class TitleRatingSite {
    IMDB,
    LETTERBOXD,
}
