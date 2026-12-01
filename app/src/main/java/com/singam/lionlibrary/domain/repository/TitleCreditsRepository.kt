package com.singam.lionlibrary.domain.repository

import com.singam.lionlibrary.domain.model.TitleCredits
import kotlinx.coroutines.flow.Flow

interface TitleCreditsRepository {
    /** Emits the local lookup result first (null if uncached), then any refreshed credits. */
    fun observeCredits(tmdbId: Int, isMovie: Boolean): Flow<TitleCredits?>
}
