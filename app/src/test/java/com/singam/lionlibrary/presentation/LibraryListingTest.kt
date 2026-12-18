package com.singam.lionlibrary.presentation

import assertk.assertThat
import assertk.assertions.*
import com.singam.lionlibrary.domain.model.LibrarySort
import com.singam.lionlibrary.domain.model.MediaType
import com.singam.lionlibrary.presentation.library.libraryListing
import com.singam.lionlibrary.testing.media
import org.junit.jupiter.api.Test

class LibraryListingTest {
    private fun local(id: Long, title: String) =
        media(id, title = title, tmdbId = null, isUnidentified = true)

    @Test
    fun `local series have one card each with numeric ordering and extras last`() {
        val extra =
            local(1, "Battlecry")
                .copy(
                    mediaType = MediaType.TV_SHOW,
                    sourceShowTitle = "Samurai Champloo",
                    sourceSeason = 0,
                    sourceEpisode = 1,
                )
        val files =
            listOf(
                extra,
                local(2, "Cowboy Bebop S00E03 Knockin' On Heaven's Door"),
                local(3, "Cowboy Bebop S00E01 Mish Mash Blues"),
                local(4, "Samurai Champloo S1E10"),
                local(5, "Samurai Champloo S1E2")
                    .copy(
                        sourceShowTitle = "Samurai Champloo",
                        sourceSeason = 1,
                        sourceEpisode = 2,
                        sourceEpisodeEnd = 3,
                    ),
                local(6, "Samurai Champloo S02E01"),
            )
        val result = libraryListing(files, LibrarySort.TITLE_ASC)
        assertThat(result.cards.map { it.title })
            .containsExactly("Cowboy Bebop", "Samurai Champloo")
        assertThat(result.episodes.getValue(3).map { it.id }).containsExactly(3L, 2L)
        val samurai = result.episodes.getValue(5)
        assertThat(samurai.map { it.id }).containsExactly(5L, 4L, 6L, 1L)
        assertThat(samurai.first().sourceEpisodeEnd).isEqualTo(3)
        assertThat(libraryListing(files, LibrarySort.TITLE_DESC).cards.map { it.id })
            .containsExactly(5L, 3L)
    }

    @Test
    fun `overlapping tree grants give one episode but distinct copies remain accessible`() {
        val legacy =
            local(9, "Cowboy Bebop S00E01 Mish Mash Blues")
                .copy(filePath = "content://storage/tree/disk/document/disk%2FShows%2Fone.mkv")
        val structured =
            local(10, "Cowboy Bebop S0E1")
                .copy(
                    filePath =
                        "content://storage/tree/disk%2FShows/document/disk%2FShows%2Fone.mkv",
                    mediaType = MediaType.TV_SHOW,
                    sourceShowTitle = "Cowboy Bebop",
                    sourceSeason = 0,
                    sourceEpisode = 1,
                )
        val other = legacy.copy(id = 11, filePath = legacy.filePath!!.replace("storage", "other"))
        val result = libraryListing(listOf(legacy, structured, other), LibrarySort.RECENT)
        assertThat(result.cards.single().title).isEqualTo("Cowboy Bebop")
        assertThat(result.episodes.values.single().map { it.id }).containsExactly(10L, 11L)
    }

    @Test
    fun `identified series keeps its details and same named films stay separate`() {
        val show = media(1, MediaType.ANIME, "Cowboy Bebop")
        val movie = media(2, title = "Cowboy Bebop")
        val sequel = local(3, "Rocky 2")
        val episode = local(4, "Cowboy Bebop S0E3")
        val items = listOf(show, movie, sequel, episode)
        val result = libraryListing(items, LibrarySort.RECENT)
        assertThat(result.cards).containsExactly(show, movie, sequel)
        assertThat(result.episodes.getValue(show.id).single().id).isEqualTo(episode.id)
    }
}
