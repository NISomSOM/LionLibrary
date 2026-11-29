package com.singam.lionlibrary.domain.model

/** Pure watch-history rules shared by screens, so each decision has one tested definition. */
object WatchProgressPolicy {
    /** For display only. An episode's listed runtime can fill in missing saved duration. */
    fun thumbnailFraction(
        positionMs: Long,
        durationMs: Long,
        storedFraction: Float?,
        runtimeMinutes: Int? = null,
    ): Float? {
        if (positionMs > 0 && durationMs > 0)
            return (positionMs.toDouble() / durationMs).toFloat().coerceIn(0f, 1f)
        storedFraction
            ?.takeIf { it.isFinite() && it > 0f }
            ?.let {
                return it.coerceAtMost(1f)
            }
        if (positionMs <= 0 || runtimeMinutes == null || runtimeMinutes <= 0) return null
        return (positionMs.toDouble() / (runtimeMinutes * 60_000L)).toFloat().coerceIn(0f, 1f)
    }

    /**
     * The episode a show's primary action should open. Regular seasons are preferred; specials are
     * used only when a show has nothing else. Within that pool: the most recently watched
     * unfinished episode, else the first episode not completed, else the first episode. Episodes
     * keep the caller's season/episode order.
     */
    fun resumeEpisode(episodes: List<Episode>, progress: List<WatchProgress>): Episode? {
        val pool = episodes.filter { it.seasonNumber > 0 }.ifEmpty { episodes }
        val poolIds = pool.mapTo(hashSetOf()) { it.id }
        val completed = progress.filter { it.completed }.mapTo(hashSetOf()) { it.episodeId }
        return progress
            .filter { !it.completed && it.lastPositionMs > 0 && it.episodeId in poolIds }
            .maxByOrNull { it.lastWatched }
            ?.let { record -> pool.find { it.id == record.episodeId } }
            ?: pool.firstOrNull { it.id !in completed }
            ?: pool.firstOrNull()
    }
}
