package com.singam.lionlibrary.data.remote

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.singam.lionlibrary.data.local.db.MediaDatabase
import com.singam.lionlibrary.data.mapper.toMediaEntity
import com.singam.lionlibrary.data.mapper.toMediaItem
import com.singam.lionlibrary.data.remote.api.TmdbCreditsApiService
import com.singam.lionlibrary.data.repository.TmdbTitleCreditsRepository
import com.singam.lionlibrary.domain.model.CastMember
import com.singam.lionlibrary.domain.model.MediaType
import com.singam.lionlibrary.domain.model.TitleCredits
import com.singam.lionlibrary.testing.FakeSettingsRepository
import com.singam.lionlibrary.testing.media
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.MediaType.Companion.toMediaType
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

private val creditsJson = Json { ignoreUnknownKeys = true }

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class TitleCreditsRepositoryTest {
    private val settings = FakeSettingsRepository().apply { tmdbApiKey.value = "test-key" }
    private lateinit var database: MediaDatabase
    private val dao
        get() = database.mediaDao()

    @Before
    fun openDatabase() {
        database =
            Room.inMemoryDatabaseBuilder(
                    ApplicationProvider.getApplicationContext(),
                    MediaDatabase::class.java,
                )
                .build()
    }

    @After fun closeDatabase() = database.close()

    @Test
    fun movieCreditsReachEveryMatchingRowAndSurviveAnUnavailableProvider() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            dao.insert(media(1, tmdbId = 42).copy(letterboxdRating = 4f).toMediaEntity())
            dao.insert(media(2, tmdbId = 42).toMediaEntity())
            dao.insert(media(3, MediaType.ANIME, tmdbId = 42).toMediaEntity())
            server.enqueue(
                MockResponse(
                    body =
                        """
                    {
                      "crew":[{"name":"Writer","job":"Writer"},{"name":"Director","job":"Director"}],
                      "cast":[{"name":"Second","order":2},{"name":"First","order":0,"character":"Lead"}]
                    }
                """
                )
            )
            val expected =
                TitleCredits(
                    listOf("Director"),
                    listOf(CastMember("First", "Lead"), CastMember("Second")),
                )
            val repository = repository(server)
            repository.refreshCredits(requireNotNull(dao.getById(1)))
            val request = server.takeRequest(2, TimeUnit.SECONDS)?.url
            assertEquals("/movie/42/credits", request?.encodedPath)
            assertEquals(expected, dao.getById(1)?.toMediaItem()?.titleCredits)
            assertEquals(4f, dao.getById(1)?.letterboxdRating)
            assertEquals(expected, dao.getById(2)?.toMediaItem()?.titleCredits)
            assertNull(dao.getById(3)?.toMediaItem()?.titleCredits)

            repository.refreshCredits(requireNotNull(dao.getById(2)))
            assertEquals(1, server.requestCount)

            dao.update(requireNotNull(dao.getById(1)).copy(titleCreditsUpdatedAt = 1))
            server.enqueue(MockResponse(code = 503))
            repository.refreshCredits(requireNotNull(dao.getById(1)))
            assertEquals(expected, dao.getById(1)?.toMediaItem()?.titleCredits)
            assertEquals(2, server.requestCount)
        }
    }

    @Test
    fun seriesCreditsUseCreatorsAndTheMostFrequentRoleAcrossTheSeries() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            dao.insert(media(1, MediaType.TV_SHOW, tmdbId = 42).toMediaEntity())
            server.enqueue(
                MockResponse(
                    body =
                        """
                    {
                      "created_by":[{"name":"Series Creator"}],
                      "aggregate_credits":{
                        "cast":[{"name":"Series Actor","roles":[
                          {"character":"Guest","episode_count":1},
                          {"character":"Main Character","episode_count":42}
                        ]}],
                        "crew":[{"name":"Episode Director","jobs":[{"job":"Director"}]}]
                      }
                    }
                """
                )
            )
            repository(server).refreshCredits(requireNotNull(dao.getById(1)))
            assertEquals(
                TitleCredits(
                    listOf("Series Creator"),
                    listOf(CastMember("Series Actor", "Main Character")),
                ),
                dao.getById(1)?.toMediaItem()?.titleCredits,
            )
            val request = server.takeRequest(2, TimeUnit.SECONDS)?.url
            assertEquals("/tv/42", request?.encodedPath)
            assertEquals("aggregate_credits", request?.queryParameter("append_to_response"))
        }
    }

    private fun repository(server: MockWebServer): TmdbTitleCreditsRepository {
        val api =
            Retrofit.Builder()
                .baseUrl(server.url("/"))
                .addConverterFactory(
                    creditsJson.asConverterFactory("application/json".toMediaType())
                )
                .build()
                .create(TmdbCreditsApiService::class.java)
        return TmdbTitleCreditsRepository(api, settings, dao)
    }
}
