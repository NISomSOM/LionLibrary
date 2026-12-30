package com.singam.lionlibrary.data.remote

import com.singam.lionlibrary.domain.model.MediaType
import com.singam.lionlibrary.domain.model.PlaybackTarget
import com.singam.lionlibrary.domain.repository.OnlineSubtitle
import com.singam.lionlibrary.domain.repository.SubtitleError
import com.singam.lionlibrary.domain.repository.SubtitleException
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okio.Buffer
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class SubDlClientTest {
    @Test
    fun episodeDownloadUsesCurrentKeyInHeaderAndDiscardsEchoedCredentials() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            server.enqueue(
                MockResponse(
                    body =
                        """
                        {"status":true,"subtitles":[
                          {"release_name":"Season pack","full_season":true,"unpack_files":[
                            {"name":"WEB.srt","url":"/subtitle/pack/web","season":2,"episode":4,"language":"EN"},
                            {"name":"Blu-ray.srt","url":"/subtitle/pack/disc?api_key=test-key","season":2,"episode":4,"language":"EN","hi":true},
                            {"name":"Wrong episode.srt","url":"/subtitle/pack/wrong","season":2,"episode":5},
                            {"name":"Wrong season.srt","url":"/subtitle/pack/wrong2","season":1,"episode":4}
                          ]},
                          {"url":"https://example.test/subtitle/other.zip?api_key=test-key","season":2,"episode":4}
                        ]}
                        """
                            .trimIndent()
                )
            )
            server.enqueue(MockResponse(body = cue))
            val client = client(server)
            val results = client.search("test-key", episode, episode.title, "EN")
            assertEquals(listOf("WEB", "Blu-ray"), results.map { it.release })
            assertEquals(listOf("WEB.srt", "Blu-ray.srt"), results.map { it.fileName })
            assertTrue(results.last().hearingImpaired)
            assertEquals("/subtitle/pack/disc", results.last().path)
            val request = server.takeRequest().url
            assertEquals("42", request.queryParameter("tmdb_id"))
            assertEquals("tv", request.queryParameter("type"))
            assertEquals("2", request.queryParameter("season_number"))
            assertEquals("4", request.queryParameter("episode_number"))
            assertEquals("EN", request.queryParameter("languages"))
            val download = client.download(results.last(), "updated-key")
            assertEquals("srt", download.extension)
            assertArrayEquals(cue.toByteArray(), download.bytes)
            val raw = server.takeRequest()
            assertEquals("/subtitle/pack/disc", raw.url.encodedPath)
            assertNull(raw.url.query)
            assertEquals("updated-key", raw.headers["x-api-key"])
        }
    }

    @Test
    fun editedMovieTitleUsesTextSearchAndArchiveCanLoadARelease() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            server.enqueue(
                MockResponse(
                    body =
                        """
                        {"status":true,"subtitles":[{"name":"archive.zip","release_name":"My.Release",
                        "url":"/subtitle/one.zip?api_key=test-key","lang":"FR"}]}
                        """
                            .trimIndent()
                )
            )
            server.enqueue(
                MockResponse.Builder()
                    .body(Buffer().write(zip("nested/My.Release.srt" to cue)))
                    .build()
            )
            val client = client(server)
            val movie = episode.copy(episodeId = 0, type = MediaType.MOVIE)
            val result = client.search("test-key", movie, "Edited title", "FR").single()
            val query = server.takeRequest().url
            assertEquals("Edited title", query.queryParameter("film_name"))
            assertNull(query.queryParameter("tmdb_id"))
            assertNull(query.queryParameter("episode_number"))
            assertEquals("movie", query.queryParameter("type"))
            assertEquals("FR", result.language)
            assertEquals("/subtitle/one.zip", result.path)
            assertArrayEquals(cue.toByteArray(), client.download(result, "current-key").bytes)
            val archive = server.takeRequest()
            assertNull(archive.url.query)
            assertEquals("current-key", archive.headers["x-api-key"])
        }
    }

    @Test
    fun invalidKeyAndAmbiguousOrInvalidDownloadsAreRecoverableErrors() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            server.enqueue(MockResponse(code = 401))
            val client = client(server)
            val rejected = runCatching { client.search("bad", episode, episode.title, "EN") }
            assertEquals(
                SubtitleError.API_KEY,
                (rejected.exceptionOrNull() as SubtitleException).error,
            )
            val ambiguous = zip("one.srt" to cue, "two.srt" to cue)
            assertThrows(SubtitleException::class.java) { unzip(ambiguous, "archive") }
            server.enqueue(MockResponse(body = "<html>error page</html>"))
            val invalid = runCatching {
                client.download(
                    OnlineSubtitle("/subtitle/raw/test", "test", "EN", false, "test.srt"),
                    "test-key",
                )
            }
            assertEquals(
                SubtitleError.DOWNLOAD,
                (invalid.exceptionOrNull() as SubtitleException).error,
            )
        }
    }

    @Test
    fun downloadDistinguishesMissingAuthorizationFromQuotaAndBadFiles() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val client = client(server)
            val result = OnlineSubtitle("/subtitle/one.zip", "Swades", "EN", false)
            server.enqueue(
                MockResponse(code = 403, body = """{"error":"download_token_required"}""")
            )
            server.enqueue(MockResponse(code = 401))
            server.enqueue(MockResponse(code = 429))
            server.enqueue(MockResponse(code = 404))
            for (expected in
                listOf(
                    SubtitleError.API_KEY,
                    SubtitleError.API_KEY,
                    SubtitleError.RATE_LIMIT,
                    SubtitleError.DOWNLOAD,
                )) {
                val failure = runCatching { client.download(result, "test-key") }.exceptionOrNull()
                assertEquals(expected, (failure as SubtitleException).error)
            }
        }
    }

    @Test
    fun rejectsMissingOrMalformedKeysUntrustedPathsAndRedirects() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val client = client(server)
            val result = OnlineSubtitle("/subtitle/one.zip", "Swades", "EN", false)
            server.enqueue(
                MockResponse.Builder()
                    .code(302)
                    .addHeader("Location", server.url("/unexpected").toString())
                    .build()
            )
            server.enqueue(MockResponse(code = 404))
            for (key in listOf("", " ", "test\nkey", "test\u0000key")) {
                val failure = runCatching { client.download(result, key) }.exceptionOrNull()
                assertEquals(SubtitleError.API_KEY, (failure as SubtitleException).error)
            }
            for (path in listOf("//other.test/subtitle/one.zip", "/subtitle/one.zip?api_key=bad")) {
                val failure = runCatching { client.download(result.copy(path = path), "key") }
                assertEquals(
                    SubtitleError.DOWNLOAD,
                    (failure.exceptionOrNull() as SubtitleException).error,
                )
            }
            assertEquals(0, server.requestCount)
            val failure = runCatching { client.download(result, "key") }.exceptionOrNull()
            assertEquals(SubtitleError.DOWNLOAD, (failure as SubtitleException).error)
            assertEquals(1, server.requestCount)
        }
    }

    private fun client(server: MockWebServer) =
        SubDlClient(
            OkHttpClient(),
            Json { ignoreUnknownKeys = true },
            server.url("/api/v1/subtitles"),
            server.url("/"),
        )

    private fun zip(vararg files: Pair<String, String>): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            files.forEach { (name, text) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray())
                zip.closeEntry()
            }
        }
        return bytes.toByteArray()
    }

    private val episode =
        PlaybackTarget(
            1,
            2,
            MediaType.TV_SHOW,
            "Fixture",
            null,
            null,
            "LIBVLC",
            season = 2,
            episode = 4,
            tmdbId = 42,
        )

    private val cue = "1\n00:00:00,000 --> 00:00:12,000\nFixture subtitle\n"
}
