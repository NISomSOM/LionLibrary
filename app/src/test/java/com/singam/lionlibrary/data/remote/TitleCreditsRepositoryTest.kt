package com.singam.lionlibrary.data.remote

import android.app.Application
import com.singam.lionlibrary.data.remote.api.TmdbCreditsApiService
import com.singam.lionlibrary.data.repository.TmdbTitleCreditsRepository
import com.singam.lionlibrary.domain.model.CastMember
import com.singam.lionlibrary.domain.model.TitleCredits
import com.singam.lionlibrary.testing.FakeSettingsRepository
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.MediaType.Companion.toMediaType
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class TitleCreditsRepositoryTest {
    @get:Rule val temporaryFolder = TemporaryFolder()
    private val settings = FakeSettingsRepository().apply { tmdbApiKey.value = "test-key" }
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun movieCreditsAreOrderedAndPersistWhenTmdbIsUnavailable() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val cache = temporaryFolder.newFolder()
            server.enqueue(
                MockResponse(
                    body =
                        """
                        {
                          "crew": [
                            {"name":"Writer","job":"Writer"},
                            {"name":"Director One","job":"Director"},
                            {"name":"Director Two","job":"Director"}
                          ],
                          "cast": [
                            {"name":"Second Actor","order":2,"character":""},
                            {"name":"First Actor","order":0,"character":"Lead Role"}
                          ]
                        }
                        """
                )
            )
            val expected =
                TitleCredits(
                    listOf("Director One", "Director Two"),
                    listOf(CastMember("First Actor", "Lead Role"), CastMember("Second Actor")),
                )
            val api = createApi(server)
            val first = TmdbTitleCreditsRepository(api, settings, json, cache)
            assertEquals(listOf(null, expected), first.observeCredits(42, isMovie = true).toList())
            assertEquals(
                "/movie/42/credits",
                server.takeRequest(2, TimeUnit.SECONDS)?.url?.encodedPath,
            )

            val reopened = TmdbTitleCreditsRepository(api, settings, json, cache)
            assertEquals(listOf(expected), reopened.observeCredits(42, isMovie = true).toList())
            assertEquals(1, server.requestCount)

            assertTrue(cache.resolve("movie_42.json").setLastModified(1))
            server.enqueue(MockResponse(code = 503))
            assertEquals(listOf(expected), reopened.observeCredits(42, isMovie = true).toList())
            assertEquals(2, server.requestCount)
        }
    }

    @Test
    fun concurrentHomeAndDetailsRequestsShareOneFetch() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val response =
                MockResponse.Builder()
                    .body("""{"crew":[{"job":"Director","name":"Director"}]}""")
                    .headersDelay(300, TimeUnit.MILLISECONDS)
                    .build()
            server.enqueue(response)
            server.enqueue(response)
            val repository =
                TmdbTitleCreditsRepository(
                    createApi(server),
                    settings,
                    json,
                    temporaryFolder.newFolder(),
                )
            val home = async { repository.observeCredits(42, isMovie = true).toList() }
            val details = async { repository.observeCredits(42, isMovie = true).toList() }
            val expected = TitleCredits(listOf("Director"), emptyList())
            assertEquals(expected, home.await().last())
            assertEquals(expected, details.await().last())
            assertEquals(1, server.requestCount)
        }
    }

    @Test
    fun seriesCreditsUseCreatorsAndTheMostFrequentRoleFromTheWholeSeries() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            server.enqueue(
                MockResponse(
                    body =
                        """
                        {
                          "created_by": [{"name":"Series Creator"}],
                          "aggregate_credits": {
                            "cast": [
                              {
                                "name":"Series Actor",
                                "roles":[
                                  {"character":"Guest","episode_count":1},
                                  {"character":"Main Character","episode_count":42}
                                ]
                              }
                            ],
                            "crew":[{"name":"Episode Director","jobs":[{"job":"Director"}]}]
                          }
                        }
                        """
                )
            )
            val repository =
                TmdbTitleCreditsRepository(
                    createApi(server),
                    settings,
                    json,
                    temporaryFolder.newFolder(),
                )
            assertEquals(
                listOf(
                    null,
                    TitleCredits(
                        listOf("Series Creator"),
                        listOf(CastMember("Series Actor", "Main Character")),
                    ),
                ),
                repository.observeCredits(42, isMovie = false).toList(),
            )
            val request = server.takeRequest(2, TimeUnit.SECONDS)?.url
            assertEquals("/tv/42", request?.encodedPath)
            assertEquals("aggregate_credits", request?.queryParameter("append_to_response"))
        }
    }

    private fun createApi(server: MockWebServer): TmdbCreditsApiService =
        Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(TmdbCreditsApiService::class.java)
}
