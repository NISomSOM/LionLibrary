package com.singam.lionlibrary.data.remote.api

import com.singam.lionlibrary.data.remote.dto.MovieCreditsDto
import com.singam.lionlibrary.data.remote.dto.SeriesCreditsDto
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface TmdbCreditsApiService {
    @GET("movie/{id}/credits")
    suspend fun getMovieCredits(@Path("id") id: Int, @Query("api_key") key: String): MovieCreditsDto

    @GET("tv/{id}?append_to_response=aggregate_credits")
    suspend fun getSeriesCredits(
        @Path("id") id: Int,
        @Query("api_key") key: String,
    ): SeriesCreditsDto
}
