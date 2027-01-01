package com.singam.lionlibrary.presentation

import android.net.Uri
import android.util.Log
import androidx.media3.common.Player
import androidx.media3.exoplayer.video.PlaceholderSurface
import androidx.test.platform.app.InstrumentationRegistry
import com.singam.lionlibrary.presentation.player.engine.ExoPlayerEngine
import java.util.concurrent.ConcurrentLinkedQueue
import kotlinx.coroutines.*
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Opt-in device benchmark for long local videos. Pass a comma-separated list of readable content
 * URIs or MediaStore IDs in playbackIds. No library writes, activity or speaker output. The test
 * app must already have read access. Set holdMs to sample sustained 1x and 2x playback. The
 * timestamps measure submission and scheduled release, not display panel scanout. Use pauseLoops
 * for additional pause cycles at different frame phases. Set resumeOnlyMs to repeat a single
 * saved-position start with a fresh engine each round.
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class PlaybackLatencyTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val args = InstrumentationRegistry.getArguments()
    private val context = instrumentation.targetContext

    private data class Frame(val pts: Long, val submitted: Long, val release: Long)

    @Test
    fun measure() {
        val ids = args.getString("playbackIds")
        assumeTrue(!ids.isNullOrBlank())
        runBlocking(Dispatchers.Main) {
            val surface = PlaceholderSurface.newInstance(context, false)
            try {
                repeat(args.getString("rounds", "1").toInt()) { round ->
                    ids!!.split(',').forEachIndexed { index, id ->
                        val uri =
                            if (id.startsWith("content://")) Uri.parse(id)
                            else Uri.parse("content://media/external/video/media/${id.toLong()}")
                        val only = args.getString("resumeOnlyMs")?.toLong()
                        if (only != null) {
                            require(only > 0)
                            benchmark(surface, uri, index, round, only)
                        } else {
                            val start = 1_803_317L + 67_123 * round
                            benchmark(surface, uri, index, round, 0)
                            benchmark(surface, uri, index, round, start)
                        }
                    }
                }
            } finally {
                surface.release()
            }
        }
    }

    private suspend fun benchmark(
        surface: PlaceholderSurface,
        uri: Uri,
        index: Int,
        round: Int,
        start: Long,
    ) {
        val engine = ExoPlayerEngine(context)
        val exo = engine.exoPlayer
        val frames = ConcurrentLinkedQueue<Frame>()
        var buffering = 0
        try {
            exo.volume = 0f
            exo.setVideoSurface(surface)
            exo.setVideoFrameMetadataListener { pts, release, _, _ ->
                frames.add(Frame(pts / 1000, System.nanoTime(), release))
            }
            exo.addListener(
                object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_BUFFERING) buffering++
                    }
                }
            )
            suspend fun sample(label: String, target: Long, issue: suspend () -> Unit) {
                val dropped = exo.videoDecoderCounters?.droppedBufferCount ?: 0
                val skipped = exo.videoDecoderCounters?.skippedInputBufferCount ?: 0
                buffering = 0
                frames.clear()
                val begin = System.nanoTime()
                issue()
                // A callback from the old position can arrive after seekTo returns on main.
                // Fence playback-thread commands, especially for a backwards seek after a
                // long hold. Keep the original start time and validate the very first new PTS.
                val boundary =
                    if (label == "seek" || label == "speed" || label == "burst") {
                        val processed = CompletableDeferred<Long>()
                        exo.createMessage { _, _ -> processed.complete(System.nanoTime()) }.send()
                        withTimeout(25000) { processed.await() }
                    } else begin
                withTimeout(25000) {
                    while (frames.none { it.submitted >= boundary } || !exo.isPlaying) {
                        exo.playerError?.let { throw it }
                        delay(5)
                    }
                }
                val playing = (System.nanoTime() - begin) / 1_000_000
                val hold =
                    if (label == "resume" || label == "speed")
                        args.getString("holdMs", "750").toLong().coerceIn(750L, 60_000L)
                    else 750L
                delay(hold)
                exo.playerError?.let { throw it }
                val seen = frames.filter { it.submitted >= boundary }
                val first = seen.first()
                val ms = (first.submitted - begin) / 1_000_000
                val scheduled = (first.release - begin) / 1_000_000
                val gaps = seen.zipWithNext { a, b -> (b.submitted - a.submitted) / 1_000_000 }
                val releaseGaps = seen.zipWithNext { a, b -> (b.release - a.release) / 1_000_000 }
                val intervals = seen.zipWithNext { a, b -> b.pts - a.pts }
                val ptsGap = intervals.maxOrNull()
                val gap = gaps.maxOrNull()
                val sustained = gaps.drop(1).maxOrNull()
                val counters = checkNotNull(exo.videoDecoderCounters)
                counters.ensureUpdated()
                val format = checkNotNull(exo.videoFormat)
                val row =
                    "file=$index round=$round op=$label target=$target pts=${first.pts} " +
                        "first=$ms playing=$playing gap=$gap frames=${seen.size} buffers=$buffering " +
                        "drops=${counters.droppedBufferCount-dropped} skipped=${counters.skippedInputBufferCount-skipped} " +
                        "width=${format.width} height=${format.height} mime=${format.sampleMimeType} " +
                        "sustained=$sustained hold=$hold scheduled=$scheduled " +
                        "releaseGap=${releaseGaps.maxOrNull()} steadyReleaseGap=${releaseGaps.drop(1).maxOrNull()} " +
                        "ptsGap=$ptsGap rate=${format.frameRate} preCommand=${frames.count { it.submitted < boundary }}"
                Log.i("LionPerf", row)
                instrumentation.sendStatus(
                    2,
                    android.os.Bundle().apply { putString("timing", row) },
                )
                check(seen.size >= 2)
                if (label != "unpause") {
                    // MKV tracks can omit DefaultDuration. Use media PTS (independent of
                    // playback speed), allowing a millisecond for rounding to the log timebase.
                    val toleranceMs =
                        if (format.frameRate > 0) {
                            kotlin.math.ceil(1000.0 / format.frameRate).toLong()
                        } else {
                            val positive = intervals.filter { it > 0 }.sorted()
                            check(positive.isNotEmpty()) { row }
                            positive[positive.size / 2] + 1
                        }
                    check(kotlin.math.abs(first.pts - target) <= toleranceMs) { row }
                }
            }
            sample(if (start == 0L) "open" else "resume", start) {
                engine.setMedia(uri, null, start)
                engine.play()
            }
            if (start > 0 && !args.containsKey("resumeOnlyMs")) {
                engine.pause()
                delay(350)
                sample("unpause", engine.currentPositionMs) { engine.play() }
                repeat(args.getString("pauseLoops", "0").toInt().coerceIn(0, 100)) { i ->
                    delay((i * 17L + 11L) % 43)
                    engine.pause()
                    delay(350)
                    sample("unpause", engine.currentPositionMs) { engine.play() }
                }
                for (delta in listOf(12_341L, 24_682L, 130_711L, 142_941L)) {
                    sample("seek", start + delta) { engine.seekTo(start + delta) }
                }
                if (args.getString("burst") == "true") {
                    sample("burst", start + 243_111L) {
                        for (offset in listOf(213_111L, 223_111L, 233_111L)) {
                            engine.seekTo(start + offset)
                            delay(55)
                        }
                        engine.seekTo(start + 243_111L)
                    }
                }
                engine.setPlaybackSpeed(2f)
                sample("speed", start + 301_235L) { engine.seekTo(start + 301_235L) }
            }
        } finally {
            engine.release()
        }
    }
}
