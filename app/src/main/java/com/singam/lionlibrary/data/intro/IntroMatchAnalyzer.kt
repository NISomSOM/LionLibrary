package com.singam.lionlibrary.data.intro

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.core.net.toUri
import com.singam.lionlibrary.BuildConfig
import com.singam.lionlibrary.data.local.db.dao.EpisodeDao
import com.singam.lionlibrary.data.local.db.dao.IntroEpisodeFile
import com.singam.lionlibrary.data.remote.TheIntroDbDataSource
import com.singam.lionlibrary.domain.model.IntroHint
import com.singam.lionlibrary.domain.model.IntroTheme
import com.singam.lionlibrary.domain.model.OperationResult
import com.singam.lionlibrary.domain.model.SkipLookupKey
import com.singam.lionlibrary.domain.model.SkipSegment
import com.singam.lionlibrary.domain.model.SkipSegmentType
import com.singam.lionlibrary.domain.model.SkipSource
import com.singam.lionlibrary.domain.repository.SettingsRepository
import com.singam.lionlibrary.domain.usecase.IntroThemeMatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first

internal class IntroMatchAnalyzer(
    context: Context,
    private val episodes: EpisodeDao,
    private val cache: IntroMatchCache,
    private val provider: TheIntroDbDataSource,
    private val settings: SettingsRepository,
) {
    private val reader = EpisodeAudioReader(context)

    private data class File(
        val episode: IntroEpisodeFile,
        val uri: Uri,
        val identity: IntroMatchCache.Identity,
    )

    private data class Audio(
        val startMs: Long,
        val pcm: ShortArray,
        val hint: IntroHint?,
        val namedChapter: Boolean = false,
    ) {
        fun hintRange(): IntroThemeMatcher.Range? = hint?.let {
            IntroThemeMatcher.Range(samples(it.startMs - startMs), samples(it.endMs - startMs))
        }
    }

    suspend fun analyze() {
        val groups = episodes.introCandidates().groupBy { it.tmdbId to it.seasonNumber }
        for ((season, candidates) in groups) {
            currentCoroutineContext().ensureActive()
            val files = candidates.mapNotNull { episode ->
                val uri = episode.filePath.toUri()
                safely { cache.identity(uri) }?.let { File(episode, uri, it) }
            }
            if (files.isEmpty()) continue
            val (tmdb, number) = season
            var theme = cache.theme(tmdb, number)
            val samples = mutableMapOf<File, Audio>()
            if (theme == null) {
                val seeds = files.distinctBy { it.episode.episodeNumber }.take(SEED_LIMIT)
                if (seeds.size < 3) continue
                val signature = seeds.joinToString("") { it.identity.key }
                val online = settings.onlineSkipTimes.first()
                if (cache.recentlyCheckedSeason(tmdb, number, signature, online)) continue
                theme = train(seeds, samples, online)
                if (BuildConfig.DEBUG)
                    Log.i(
                        TAG,
                        "Theme training ${tmdb}/${number}: ${theme != null} (${samples.size} usable windows)",
                    )
                if (theme == null) {
                    cache.saveSeasonCheck(tmdb, number, signature, online)
                    continue
                }
                cache.saveTheme(tmdb, number, theme)
            }
            for (file in files) {
                currentCoroutineContext().ensureActive()
                val saved = cache.episode(file.episode.id, file.identity)
                if (saved != null && (saved.intro != null || cache.isRecent(saved.checkedAt)))
                    continue
                val intro = safely {
                    samples[file]?.let { match(theme, it) } ?: matchFile(file, theme)
                }
                safely {
                    if (cache.identity(file.uri) == file.identity)
                        cache.saveEpisode(file.episode.id, file.identity, intro)
                }
            }
        }
    }

    private suspend fun train(
        seeds: List<File>,
        samples: MutableMap<File, Audio>,
        online: Boolean,
    ): IntroTheme? {
        for (file in seeds) {
            val sample =
                safely {
                    val info = reader.inspect(file.uri) ?: return@safely null
                    val hint =
                        info.chapter
                            ?: (if (online) hint(file, info.durationMs) else null)
                            ?: return@safely null
                    read(file, info.durationMs, hint)?.copy(namedChapter = info.chapter != null)
                } ?: continue
            samples[file] = sample
            if (samples.size < 3) continue
            for (seed in samples.values) {
                val range = seed.hintRange() ?: continue
                val witnesses = samples.values.filter { it !== seed }.map { it.pcm }
                val theme =
                    if (seed.namedChapter) {
                        // The chapter gives exact boundaries for the seed. Verify the audio in
                        // two other files before using it to fill missing chapters.
                        IntroThemeMatcher.template(seed.pcm, range, interiorMarginMs = 2_000)
                            ?.takeIf { candidate ->
                                witnesses.count { IntroThemeMatcher.find(candidate, it) != null } >=
                                    2
                            }
                    } else IntroThemeMatcher.learn(seed.pcm, range, witnesses)
                if (theme != null) return theme
            }
        }

        // Covers seasons that providers do not index, including local/offline anime libraries.
        val windows = seeds.mapNotNull { file ->
            safely {
                val duration = reader.inspect(file.uri)?.durationMs ?: return@safely null
                read(file, duration, null)
            }
                ?.let { file to it }
        }
        for (batch in windows.chunked(3)) {
            if (batch.size < 3) break
            val season = IntroThemeMatcher.discover(batch.map { it.second.pcm })
            if (season != null) {
                for ((file, window) in batch) samples[file] = window
                return season
            }
        }
        return null
    }

    private suspend fun matchFile(file: File, theme: IntroTheme): SkipSegment? {
        val info = reader.inspect(file.uri) ?: return null
        val duration = info.durationMs
        val hint =
            info.chapter ?: (if (settings.onlineSkipTimes.first()) hint(file, duration) else null)
        hint
            ?.let { read(file, duration, it) }
            ?.let { match(theme, it) }
            ?.let {
                return it
            }
        return read(file, duration, hint, WIDE_PADDING_MS)?.let { match(theme, it) }
    }

    private suspend fun hint(file: File, duration: Long): IntroHint? {
        val episode = file.episode
        val key = SkipLookupKey(episode.tmdbId, false, episode.seasonNumber, episode.episodeNumber)
        return when (val result = provider.introHint(key, duration)) {
            is OperationResult.Success -> result.data
            is OperationResult.Failure -> null
        }
    }

    private suspend fun read(
        file: File,
        duration: Long,
        hint: IntroHint?,
        paddingMs: Long = PADDING_MS,
    ): Audio? {
        val start = hint?.let { (it.startMs - paddingMs).coerceAtLeast(0) } ?: 0L
        val end = (hint?.let { it.endMs + paddingMs } ?: OPENING_WINDOW_MS).coerceAtMost(duration)
        if (end - start < 5_000) return null
        val pcm = reader.read(file.uri, start, end) ?: return null
        return Audio(start, pcm, hint)
    }

    private fun match(theme: IntroTheme, audio: Audio): SkipSegment? {
        val match = IntroThemeMatcher.find(theme, audio.pcm) ?: return null
        return SkipSegment(
            SkipSegmentType.INTRO,
            audio.startMs + match.start * 1_000L / IntroThemeMatcher.SAMPLE_RATE,
            audio.startMs + match.end * 1_000L / IntroThemeMatcher.SAMPLE_RATE,
            SkipSource.LOCAL_THEME,
        )
    }

    private suspend fun <T> safely(block: suspend () -> T): T? =
        try {
            currentCoroutineContext().ensureActive()
            block()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            if (BuildConfig.DEBUG) Log.i(TAG, "Could not analyze episode audio", failure)
            null
        }

    private companion object {
        const val TAG = "IntroMatch"
        const val SEED_LIMIT = 6
        const val PADDING_MS = 12_000L
        const val WIDE_PADDING_MS = 35_000L
        const val OPENING_WINDOW_MS = 150_000L

        fun samples(ms: Long) = (ms * IntroThemeMatcher.SAMPLE_RATE / 1_000).toInt()
    }
}
