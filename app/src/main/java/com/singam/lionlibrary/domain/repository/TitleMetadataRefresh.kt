package com.singam.lionlibrary.domain.repository

/** Background refresh owner. Both screens continue to observe the regular library records. */
interface TitleMetadataRefresh {
    fun prioritize(mediaIds: List<Long>)

    suspend fun runWhileActive()
}
