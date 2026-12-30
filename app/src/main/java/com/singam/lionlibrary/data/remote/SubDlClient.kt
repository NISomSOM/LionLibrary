package com.singam.lionlibrary.data.remote

import com.singam.lionlibrary.domain.model.PlaybackTarget
import com.singam.lionlibrary.domain.repository.OnlineSubtitle
import com.singam.lionlibrary.domain.repository.SubtitleError
import com.singam.lionlibrary.domain.repository.SubtitleException
import java.io.IOException
import java.util.Locale
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

internal class SubDlClient(
    client: OkHttpClient,
    private val json: Json,
    private val searchEndpoint: HttpUrl = "https://api.subdl.com/api/v1/subtitles".toHttpUrl(),
    private val downloadEndpoint: HttpUrl = "https://dl.subdl.com/".toHttpUrl(),
) {
    // Both endpoints carry credentials. Never forward them to a redirect target.
    private val client = client.newBuilder().followRedirects(false).build()

    suspend fun search(
        apiKey: String,
        target: PlaybackTarget,
        query: String,
        language: String,
    ): List<OnlineSubtitle> {
        val episode = target.episode.takeIf { target.episodeId != 0L }
        val season = target.season.takeIf { target.episodeId != 0L }
        val originalTitle = query.equals(target.title.trim(), ignoreCase = true)
        val base =
            searchEndpoint
                .newBuilder()
                .addQueryParameter("api_key", apiKey)
                .addQueryParameter("type", if (target.episodeId == 0L) "movie" else "tv")
                .addQueryParameter("languages", language)
                .addQueryParameter("subs_per_page", "30")
                .addQueryParameter("unpack", "1")
                .addQueryParameter("client", "custom_integration")
                .apply {
                    season?.let { addQueryParameter("season_number", it.toString()) }
                    episode?.let { addQueryParameter("episode_number", it.toString()) }
                }
                .build()

        suspend fun request(url: HttpUrl): List<OnlineSubtitle> {
            val bytes =
                read(Request.Builder().url(url).build(), MAX_SEARCH_BYTES, SubtitleError.NETWORK)
            val response =
                try {
                    json.decodeFromString<SearchResponse>(bytes.decodeToString())
                } catch (_: SerializationException) {
                    throw SubtitleException(SubtitleError.NETWORK)
                }
            if (!response.status) {
                val error = response.error.orEmpty().lowercase(Locale.ROOT)
                when {
                    "api key" in error || "api_key" in error || "unauthorized" in error ->
                        throw SubtitleException(SubtitleError.API_KEY)
                    "limit" in error -> throw SubtitleException(SubtitleError.RATE_LIMIT)
                    "not found" in error || "no subtitle" in error || "no result" in error ->
                        return emptyList()
                    else -> throw SubtitleException(SubtitleError.NETWORK)
                }
            }
            return response.subtitles
                .flatMap { entry ->
                    val files =
                        entry.unpack_files.mapNotNull { file ->
                            val name = file.name ?: return@mapNotNull null
                            val path = file.url.downloadPath(rawPath) ?: return@mapNotNull null
                            if (
                                subtitleExtension(name) !in subtitleExtensions ||
                                    (episode != null && file.episode != episode) ||
                                    (season != null && file.season != null && file.season != season)
                            )
                                return@mapNotNull null
                            OnlineSubtitle(
                                path,
                                file.release_name.nonBlank() ?: name.substringBeforeLast('.'),
                                file.language.nonBlank() ?: entry.language.nonBlank() ?: language,
                                file.hi ?: entry.hi,
                                name,
                            )
                        }
                    if (files.isNotEmpty()) files
                    else {
                        val path = entry.url.downloadPath(archivePath)
                        if (
                            path != null &&
                                !entry.full_season &&
                                (episode == null ||
                                    ((entry.episode ?: entry.episode_from) == episode &&
                                        (entry.episode_end ?: episode) <= episode)) &&
                                (season == null || entry.season == null || entry.season == season)
                        )
                            listOf(
                                OnlineSubtitle(
                                    path,
                                    entry.release_name.nonBlank() ?: entry.name.nonBlank() ?: path,
                                    entry.language.nonBlank() ?: entry.lang.nonBlank() ?: language,
                                    entry.hi,
                                )
                            )
                        else emptyList()
                    }
                }
                .distinctBy { it.path }
                .take(60)
        }

        if (originalTitle && target.tmdbId != null) {
            val identified =
                request(
                    base.newBuilder().addQueryParameter("tmdb_id", target.tmdbId.toString()).build()
                )
            if (identified.isNotEmpty()) return identified
        }
        return request(
            base
                .newBuilder()
                .addQueryParameter("film_name", query)
                .apply {
                    if (originalTitle && target.episodeId == 0L)
                        target.year?.let { addQueryParameter("year", it.toString()) }
                }
                .build()
        )
    }

    suspend fun download(result: OnlineSubtitle, apiKey: String): SubtitlePayload {
        if (apiKey.isBlank() || apiKey.any { it !in '!'..'~' })
            throw SubtitleException(SubtitleError.API_KEY)
        val isArchive = result.fileName == null
        val permitted = if (isArchive) archivePath else rawPath
        if (!permitted.matches(result.path)) throw SubtitleException(SubtitleError.DOWNLOAD)
        // Authenticate only the validated path on our configured host, never an echoed URL.
        val url = downloadEndpoint.newBuilder().encodedPath(result.path).build()
        val bytes =
            read(
                Request.Builder().url(url).header("x-api-key", apiKey).build(),
                if (isArchive) MAX_ARCHIVE_BYTES else MAX_SUBTITLE_BYTES,
                SubtitleError.DOWNLOAD,
            )
        return if (isArchive) unzip(bytes, result.release)
        else payload(subtitleExtension(requireNotNull(result.fileName)), bytes)
    }

    private suspend fun read(request: Request, limit: Long, error: SubtitleError): ByteArray =
        try {
            withContext(Dispatchers.IO) {
                client.newCall(request).await().use { response ->
                    when (response.code) {
                        401,
                        403 -> throw SubtitleException(SubtitleError.API_KEY)
                        429 -> throw SubtitleException(SubtitleError.RATE_LIMIT)
                    }
                    if (!response.isSuccessful) throw SubtitleException(error)
                    val source = response.body.source()
                    if (source.request(limit + 1)) throw SubtitleException(error)
                    source.readByteArray()
                }
            }
        } catch (_: IOException) {
            throw SubtitleException(error)
        }

    @Serializable
    private data class SearchResponse(
        val status: Boolean,
        val error: String? = null,
        val subtitles: List<Release> = emptyList(),
    )

    @Serializable
    private data class Release(
        val url: String? = null,
        val name: String? = null,
        val release_name: String? = null,
        val season: Int? = null,
        val episode: Int? = null,
        val episode_from: Int? = null,
        val episode_end: Int? = null,
        val language: String? = null,
        val lang: String? = null,
        val hi: Boolean = false,
        val full_season: Boolean = false,
        val unpack_files: List<SubtitleFile> = emptyList(),
    )

    @Serializable
    private data class SubtitleFile(
        val url: String? = null,
        val name: String? = null,
        val release_name: String? = null,
        val season: Int? = null,
        val episode: Int? = null,
        val language: String? = null,
        val hi: Boolean? = null,
    )

    private fun String?.nonBlank() = this?.takeIf { it.isNotBlank() }

    // SubDL can echo the search API key in a download URL. Keep only its validated path.
    private fun String?.downloadPath(pattern: Regex): String? =
        this?.substringBefore('?')?.takeIf(pattern::matches)

    private companion object {
        val archivePath = Regex("/subtitle/[A-Za-z0-9_-]{1,100}\\.zip")
        val rawPath = Regex("/subtitle/[A-Za-z0-9_-]{1,100}/[A-Za-z0-9_-]{1,100}")
        const val MAX_SEARCH_BYTES = 3L * 1024 * 1024
        const val MAX_ARCHIVE_BYTES = 12L * 1024 * 1024
    }
}

internal data class SubtitlePayload(val extension: String, val bytes: ByteArray)

internal val subtitleExtensions = setOf("srt", "ass", "ssa", "vtt")

internal fun subtitleExtension(name: String) =
    name.substringAfterLast('.', "").lowercase(Locale.ROOT)

private const val MAX_SUBTITLE_BYTES = 2L * 1024 * 1024

internal fun unzip(bytes: ByteArray, release: String): SubtitlePayload {
    val candidates = mutableListOf<Pair<String, SubtitlePayload>>()
    var expanded = 0L
    try {
        ZipInputStream(bytes.inputStream()).use { zip ->
            repeat(128) {
                val entry = zip.nextEntry ?: return@use
                val extension = subtitleExtension(entry.name)
                val supported = !entry.isDirectory && extension in subtitleExtensions
                val output = if (supported) java.io.ByteArrayOutputStream() else null
                val buffer = ByteArray(8192)
                var size = 0L
                while (true) {
                    val count = zip.read(buffer)
                    if (count < 0) break
                    expanded += count
                    size += count
                    if (expanded > 16L * 1024 * 1024 || (supported && size > MAX_SUBTITLE_BYTES))
                        throw SubtitleException(SubtitleError.DOWNLOAD)
                    output?.write(buffer, 0, count)
                }
                if (output != null && output.size() > 0)
                    candidates +=
                        entry.name.substringAfterLast('/').substringAfterLast('\\') to
                            payload(extension, output.toByteArray())
            }
            throw SubtitleException(SubtitleError.DOWNLOAD)
        }
    } catch (_: IOException) {
        throw SubtitleException(SubtitleError.DOWNLOAD)
    }
    return candidates.singleOrNull()?.second
        ?: candidates
            .singleOrNull { (name, _) ->
                name.substringBeforeLast('.').equals(release, ignoreCase = true)
            }
            ?.second
        ?: throw SubtitleException(SubtitleError.DOWNLOAD)
}

private fun payload(extension: String, bytes: ByteArray): SubtitlePayload {
    // Subtitle formats are text. Reject HTML error pages and files with no recognizable cue header.
    val preview = bytes.decodeToString().replace("\u0000", "").trimStart('\uFEFF', '\uFFFE').trim()
    val valid =
        when (extension) {
            "srt" -> Regex("\\d{1,2}:\\d{2}:\\d{2}[,.]\\d{3}\\s+-->").containsMatchIn(preview)
            "ass",
            "ssa" ->
                preview.contains("[Events]", ignoreCase = true) &&
                    preview.contains("Dialogue:", ignoreCase = true)
            "vtt" -> preview.startsWith("WEBVTT")
            else -> false
        }
    if (!valid) throw SubtitleException(SubtitleError.DOWNLOAD)
    return SubtitlePayload(extension, bytes)
}
