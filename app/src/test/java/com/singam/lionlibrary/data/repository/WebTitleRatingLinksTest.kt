package com.singam.lionlibrary.data.repository

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import com.singam.lionlibrary.data.remote.ImdbIdDataSource
import com.singam.lionlibrary.domain.model.DataError
import com.singam.lionlibrary.domain.model.MediaType
import com.singam.lionlibrary.domain.model.OperationResult
import com.singam.lionlibrary.domain.model.SkipLookupKey
import com.singam.lionlibrary.domain.repository.TitleRatingSite
import com.singam.lionlibrary.testing.FakeLetterboxdRepository
import com.singam.lionlibrary.testing.media
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class WebTitleRatingLinksTest {
    private val lookups = mutableListOf<SkipLookupKey>()
    private var reply: OperationResult<String?, DataError> = OperationResult.Success("tt1234567")
    private val links =
        WebTitleRatingLinks(
            object : ImdbIdDataSource {
                override suspend fun imdbId(key: SkipLookupKey) = reply.also { lookups += key }
            },
            FakeLetterboxdRepository(),
        )

    @Test
    fun `IMDb uses the movie or series ID for the selected title`() = runTest {
        assertThat(links.url(media(1, tmdbId = 23), TitleRatingSite.IMDB))
            .isEqualTo("https://www.imdb.com/title/tt1234567/")
        assertThat(links.url(media(2, MediaType.ANIME, tmdbId = 23), TitleRatingSite.IMDB))
            .isEqualTo("https://www.imdb.com/title/tt1234567/")
        assertThat(lookups).containsExactly(SkipLookupKey(23, true), SkipLookupKey(23, false))
    }

    @Test
    fun `an unavailable ID opens IMDb title search`() = runTest {
        reply = OperationResult.Failure(DataError.OFFLINE)
        assertThat(links.url(media(1, title = "Title & Part Two"), TitleRatingSite.IMDB))
            .isEqualTo("https://www.imdb.com/find/?q=Title+%26+Part+Two+2024&s=tt")
    }

    @Test
    fun `Letterboxd reuses its movie link and searches for a series`() = runTest {
        assertThat(links.url(media(1, tmdbId = 23), TitleRatingSite.LETTERBOXD))
            .isEqualTo("https://letterboxd.example/tmdb/23/")
        assertThat(
                links.url(
                    media(1, MediaType.TV_SHOW, title = "A Series"),
                    TitleRatingSite.LETTERBOXD,
                )
            )
            .isEqualTo("https://letterboxd.com/search/A%20Series%202024/")
    }
}
