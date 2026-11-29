package com.singam.lionlibrary.data.mapper

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import com.singam.lionlibrary.data.remote.dto.GenreDto
import com.singam.lionlibrary.data.remote.dto.MovieDetailsDto
import com.singam.lionlibrary.data.remote.dto.TvDetailsDto
import com.singam.lionlibrary.domain.model.MediaType
import org.junit.jupiter.api.Test

// Break vectors: anime keeping Animation, western animation losing it, Anime added twice,
// old stored rows left on the Animation shelf, and non-anime rows rewritten.
class AnimeGenresTest {
    private val animation = GenreDto(16, "Animation")
    private val action = GenreDto(28, "Action")

    @Test
    fun `anime film swaps Animation for Anime`() {
        val film =
            MovieDetailsDto(1, "Film", genres = listOf(animation, action), originalLanguage = "ja")
        assertThat(film.libraryGenres()).isEqualTo(listOf("Action", "Anime"))
    }

    @Test
    fun `western animation keeps Animation`() {
        val film =
            MovieDetailsDto(2, "Film", genres = listOf(animation, action), originalLanguage = "en")
        assertThat(film.libraryGenres()).isEqualTo(listOf("Animation", "Action"))
    }

    @Test
    fun `anime series is saved with Anime instead of Animation`() {
        val series = TvDetailsDto(3, "Series", genres = listOf(animation, action))
        assertThat(series.toMediaEntity(MediaType.ANIME, 1f, null, null).genres)
            .isEqualTo("Action,Anime")
        assertThat(series.toMediaEntity(MediaType.TV_SHOW, 1f, null, null).genres)
            .isEqualTo("Animation,Action")
    }

    @Test
    fun `rows saved before the change are corrected on read`() {
        assertThat(storedGenresForDisplay("Animation,Comedy", MediaType.ANIME.name))
            .isEqualTo("Comedy,Anime")
        assertThat(storedGenresForDisplay("Animation,Anime", MediaType.MOVIE.name))
            .isEqualTo("Anime")
        assertThat(storedGenresForDisplay("Animation,Comedy", MediaType.TV_SHOW.name))
            .isEqualTo("Animation,Comedy")
        assertThat(storedGenresForDisplay("Animation", MediaType.MOVIE.name)).isEqualTo("Animation")
        assertThat(storedGenresForDisplay(null, MediaType.ANIME.name)).isNull()
    }
}
