package com.singam.lionlibrary.presentation.library

import com.singam.lionlibrary.domain.model.LibrarySort
import com.singam.lionlibrary.domain.model.MediaItem
import com.singam.lionlibrary.domain.model.MediaType
import com.singam.lionlibrary.domain.model.documentKey

/** Only the grid is grouped. Each action in the episode picker uses an original media row. */
internal data class LibraryListing(
    val cards: List<MediaItem> = emptyList(),
    val episodes: Map<Long, List<MediaItem>> = emptyMap(),
)

internal fun libraryListing(items: List<MediaItem>, sort: LibrarySort): LibraryListing {
    val localFiles = items.filter { it.isUnidentified && it.filePath != null }
    if (localFiles.isEmpty()) return LibraryListing(items)

    // A parent Movies tree and a nested Shows tree can address the same document. Prefer
    // the scanner's structured episode over an older filename-only row for that document.
    val byDocument = localFiles.groupBy { documentKey(it.filePath!!) }
    val groups = mutableMapOf<String, MutableList<MediaItem>>()
    val seriesForId = mutableMapOf<Long, String>()
    for (rows in byDocument.values) {
        val episode =
            rows.firstOrNull { !it.sourceShowTitle.isNullOrBlank() }
                ?: rows.firstNotNullOfOrNull { it.withEpisodeNumbers() }
                ?: continue
        val key = episode.sourceShowTitle!!.trim().lowercase()
        groups.getOrPut(key) { mutableListOf() }.add(episode)
        rows.forEach { seriesForId[it.id] = key }
    }
    if (groups.isEmpty()) return LibraryListing(items)

    // A partially matched series can already have a Details page. Keep it reachable, and
    // never combine different identified shows (remakes) just because their names match.
    val shows =
        items
            .filter { !it.isUnidentified && it.mediaType != MediaType.MOVIE }
            .groupBy { it.title.trim().lowercase() }
    val episodes = mutableMapOf<Long, List<MediaItem>>()
    val cards = items.mapNotNull { item ->
        val key = seriesForId[item.id] ?: return@mapNotNull item
        val files = groups.remove(key) ?: return@mapNotNull null
        val ordered =
            files.sortedWith(
                compareBy(
                    { it.sourceSeason == 0 },
                    { it.sourceSeason },
                    { it.sourceEpisode },
                    { it.id },
                )
            )
        val show = shows[key]?.singleOrNull()
        val first = ordered.first()
        val card = show ?: first.copy(title = first.sourceShowTitle!!.trim())
        episodes[card.id] = ordered
        // The identified show already occupies its own position in the grid.
        if (show == null) card else null
    }
    // Extras may sort far from the show title. Other sorts keep the first matching row's rank.
    val byTitle = compareBy<MediaItem, String>(String.CASE_INSENSITIVE_ORDER) { it.title }
    return LibraryListing(
        when (sort) {
            LibrarySort.TITLE_ASC -> cards.sortedWith(byTitle)
            LibrarySort.TITLE_DESC -> cards.sortedWith(byTitle.reversed())
            else -> cards
        },
        episodes,
    )
}

// Old scans may only have a display title. Require an explicit season/episode token so
// sequels, years, resolutions and other numbers in movie titles never form a series.
internal val episodeToken =
    Regex(
        """\bS(\d{1,3}|\?)E(\d{1,4})(?:-E?(\d{1,4}))?\b""",
        RegexOption.IGNORE_CASE,
    )

private fun MediaItem.withEpisodeNumbers(): MediaItem? {
    val match = episodeToken.find(title) ?: return null
    val name = title.take(match.range.first).trimEnd(' ', '.', '-', '_')
    if (name.isBlank()) return null
    return copy(
        sourceShowTitle = name,
        sourceSeason = match.groupValues[1].toIntOrNull(),
        sourceEpisode = match.groupValues[2].toInt(),
        sourceEpisodeEnd = match.groupValues[3].toIntOrNull(),
    )
}
