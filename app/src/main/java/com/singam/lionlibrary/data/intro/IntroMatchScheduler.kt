package com.singam.lionlibrary.data.intro

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.util.Log
import com.singam.lionlibrary.domain.usecase.IntroMatchPlaybackGate
import com.singam.lionlibrary.domain.usecase.ScanCoordinator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

internal class IntroMatchScheduler(
    private val context: Context,
    private val cache: IntroMatchCache,
) {
    fun backfill() {
        if (!cache.backfillComplete()) schedule()
    }

    fun afterScan() {
        cache.markBackfillPending()
        schedule()
    }

    private fun schedule() {
        val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
        if (scheduler.getPendingJob(JOB_ID) != null) return
        val job =
            JobInfo.Builder(JOB_ID, ComponentName(context, IntroMatchJobService::class.java))
                .setPersisted(true)
                .setMinimumLatency(1_000)
                .setBackoffCriteria(10_000, JobInfo.BACKOFF_POLICY_LINEAR)
        if (Build.VERSION.SDK_INT >= 26) job.setRequiresBatteryNotLow(true)
        scheduler.schedule(job.build())
    }

    private companion object {
        const val JOB_ID = 7301
    }
}

class IntroMatchJobService : JobService(), KoinComponent {
    private val analyzer: IntroMatchAnalyzer by inject()
    private val cache: IntroMatchCache by inject()
    private val playback: IntroMatchPlaybackGate by inject()
    private val scanner: ScanCoordinator by inject()

    private val main = CoroutineScope(Dispatchers.Main)
    private var running: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        running = main.launch {
            val busy =
                combine(playback.activePlayers, scanner.state) { players, scan ->
                    players > 0 || scan.isScanning
                }
            if (playback.activePlayers.value > 0 || scanner.state.value.isScanning) {
                jobFinished(params, true)
                return@launch
            }
            val worker =
                launch(Dispatchers.IO) {
                    try {
                        analyzer.analyze()
                        coroutineContext.ensureActive()
                        cache.markBackfillComplete()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        Log.w("IntroMatch", "Background analysis failed", failure)
                    }
                }
            val pause = launch {
                busy.first { it }
                worker.cancelAndJoin()
                jobFinished(params, true)
            }
            worker.join()
            if (!worker.isCancelled) {
                pause.cancel()
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onDestroy() {
        running?.cancel()
        super.onDestroy()
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running?.cancel()
        running = null
        return true
    }
}
