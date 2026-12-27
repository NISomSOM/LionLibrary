package com.singam.lionlibrary.domain.usecase

import com.singam.lionlibrary.domain.model.ScanProgress
import com.singam.lionlibrary.domain.model.ScanSummary
import kotlinx.coroutines.flow.StateFlow

enum class ScanTrigger {
    MANUAL,
    AUTO,
}

data class ScanRunState(
    val isScanning: Boolean = false,
    val progress: ScanProgress? = null,
    val trigger: ScanTrigger? = null,
    val summary: ScanSummary = ScanSummary(),
)

// Single app-wide owner of library scans, so two scans never run at once.
interface ScanCoordinator {
    val state: StateFlow<ScanRunState>

    // Returns false if a scan is already running.
    fun startScan(trigger: ScanTrigger): Boolean

    // Runs at most once per process, only when a TMDB key, a folder and internet are present.
    fun autoScanOnLaunch()

    fun cancelScan()
}
