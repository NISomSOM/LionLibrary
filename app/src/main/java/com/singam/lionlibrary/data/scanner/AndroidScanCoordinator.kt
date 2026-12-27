package com.singam.lionlibrary.data.scanner

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.singam.lionlibrary.domain.model.*
import com.singam.lionlibrary.domain.repository.MetadataRepository
import com.singam.lionlibrary.domain.repository.SettingsRepository
import com.singam.lionlibrary.domain.usecase.*
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

/** App-lifetime owner: cancellation flushes completed scanner writes before releasing the run. */
class AndroidScanCoordinator(
    private val context: Context,
    private val scanLibraryUseCase: ScanLibraryUseCase,
    private val settingsRepository: SettingsRepository,
    private val metadataRepository: MetadataRepository,
    private val onScanComplete: () -> Unit = {},
) : ScanCoordinator {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val running = AtomicBoolean(false)
    private val autoAttempted = AtomicBoolean(false)
    private val ready = CompletableDeferred<Unit>()
    private var job: Job? = null
    private val mutableState = MutableStateFlow(ScanRunState())
    override val state = mutableState.asStateFlow()

    init {
        scope.launch {
            try {
                val previous = settingsRepository.scanSummary.first()
                val summary =
                    if (previous.wasRunning)
                        previous.copy(wasRunning = false, outcome = ScanOutcome.INTERRUPTED)
                    else previous
                mutableState.update { it.copy(summary = summary) }
                if (previous.wasRunning) settingsRepository.setScanSummary(summary)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.update {
                    it.copy(summary = ScanSummary(failed = 1, outcome = ScanOutcome.ERROR))
                }
            } finally {
                ready.complete(Unit)
            }
        }
    }

    @Synchronized
    override fun startScan(trigger: ScanTrigger): Boolean {
        if (!running.compareAndSet(false, true)) return false
        mutableState.update { it.copy(isScanning = true, progress = null, trigger = trigger) }
        job =
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                var summary = ScanSummary(wasRunning = true)
                try {
                    ready.await()
                    settingsRepository.setScanSummary(summary)
                    scanLibraryUseCase().collect { progress ->
                        if (progress.status == ScanStatus.COMPLETE) {
                            mutableState.update {
                                it.copy(progress = progress.copy(status = ScanStatus.SCANNING))
                            }
                            if (metadataRepository.refreshArtwork() is OperationResult.Failure) {
                                summary = summary.copy(failed = summary.failed + 1)
                            }
                        }
                        summary =
                            when (progress.status) {
                                ScanStatus.MATCHED -> summary.copy(matched = summary.matched + 1)
                                ScanStatus.UNIDENTIFIED ->
                                    summary.copy(unidentified = summary.unidentified + 1)
                                ScanStatus.SKIPPED -> summary.copy(skipped = summary.skipped + 1)
                                ScanStatus.ERROR -> summary.copy(failed = summary.failed + 1)
                                else -> summary
                            }
                        val outcome = ScanOutcome.of(progress.status)
                        outcome?.let {
                            summary = summary.copy(outcome = it)
                        }
                        mutableState.update { it.copy(progress = progress, summary = summary) }
                        val finished =
                            summary.matched +
                                summary.unidentified +
                                summary.skipped +
                                summary.failed
                        if ((finished > 0 && finished % 20 == 0) || outcome != null)
                            settingsRepository.setScanSummary(summary)
                    }
                } catch (cancelled: CancellationException) {
                    summary = summary.copy(outcome = ScanOutcome.CANCELLED)
                    throw cancelled
                } catch (_: Exception) {
                    summary = summary.copy(failed = summary.failed + 1, outcome = ScanOutcome.ERROR)
                } finally {
                    withContext(NonCancellable) {
                        ready.await()
                        summary =
                            summary.copy(
                                wasRunning = false,
                                finishedAt = System.currentTimeMillis(),
                            )
                        try {
                            settingsRepository.setScanSummary(summary)
                        } catch (_: Exception) {
                            summary =
                                summary.copy(
                                    failed = summary.failed + 1,
                                    outcome = ScanOutcome.ERROR,
                                )
                        } finally {
                            synchronized(this@AndroidScanCoordinator) {
                                running.set(false)
                                mutableState.update {
                                    it.copy(isScanning = false, summary = summary)
                                }
                            }
                        }
                        if (summary.outcome == ScanOutcome.COMPLETE) onScanComplete()
                    }
                }
            }
        return true
    }

    @Synchronized
    override fun cancelScan() {
        job?.cancel()
    }

    override fun autoScanOnLaunch() {
        if (!autoAttempted.compareAndSet(false, true)) return
        scope.launch {
            try {
                ready.await()
                if (settingsRepository.tmdbApiKey.first().isBlank()) return@launch
                if (
                    settingsRepository.moviesFolderUri.first().isBlank() &&
                        settingsRepository.showsFolderUri.first().isBlank()
                )
                    return@launch
                val cm = context.getSystemService(ConnectivityManager::class.java) ?: return@launch
                val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return@launch
                if (
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                )
                    startScan(ScanTrigger.AUTO)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                android.util.Log.w("ScanCoordinator", "Could not start the automatic library scan")
            }
        }
    }
}
