package com.singam.lionlibrary.data.repository

import com.singam.lionlibrary.data.remote.ImdbIdDataSource
import com.singam.lionlibrary.domain.model.MediaItem
import com.singam.lionlibrary.domain.model.MediaType
import com.singam.lionlibrary.domain.model.OperationResult
import com.singam.lionlibrary.domain.model.SkipLookupKey
import com.singam.lionlibrary.domain.repository.LetterboxdRepository
import com.singam.lionlibrary.domain.repository.TitleRatingLinks
import com.singam.lionlibrary.domain.repository.TitleRatingSite
import java.net.URLEncoder
import kotlinx.coroutines.withTimeoutOrNull

class WebTitleRatingLinks(
    private val imdbIds: ImdbIdDataSource,
    private val letterboxd: LetterboxdRepository,
) : TitleRatingLinks {
    override suspend fun url(media: MediaItem, site: TitleRatingSite): String =
        when (site) {
            TitleRatingSite.IMDB -> imdbUrl(media)
            TitleRatingSite.LETTERBOXD -> letterboxdUrl(media)
        }

    private suspend fun imdbUrl(media: MediaItem): String {
        val imdbId =
            media.tmdbId
                ?.takeIf { it > 0 && !media.isUnidentified }
                ?.let { id ->
                    withTimeoutOrNull(IMDB_LOOKUP_TIMEOUT_MS) {
                        val result =
                            imdbIds.imdbId(SkipLookupKey(id, media.mediaType == MediaType.MOVIE))
                        (result as? OperationResult.Success)?.data
                    }
                }
        return imdbId?.let { "https://www.imdb.com/title/$it/" }
            ?: "https://www.imdb.com/find/?q=${searchTerms(media)}&s=tt"
    }

    private fun letterboxdUrl(media: MediaItem): String {
        val id = media.tmdbId
        if (media.mediaType == MediaType.MOVIE && id != null && id > 0 && !media.isUnidentified) {
            return letterboxd.filmUrl(id)
        }
        return "https://letterboxd.com/search/${searchTerms(media).replace("+", "%20")}/"
    }

    private fun searchTerms(media: MediaItem): String =
        URLEncoder.encode(
            listOfNotNull(media.title, media.year?.takeIf { it > 0 }?.toString()).joinToString(" "),
            Charsets.UTF_8.name(),
        )

    private companion object {
        const val IMDB_LOOKUP_TIMEOUT_MS = 4_000L
    }
}
