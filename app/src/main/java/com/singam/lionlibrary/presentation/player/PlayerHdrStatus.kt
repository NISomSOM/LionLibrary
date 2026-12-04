package com.singam.lionlibrary.presentation.player

import android.os.Build
import android.view.Display
import android.view.View
import androidx.core.content.ContextCompat
import java.util.function.Consumer
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

internal enum class PlayerHdrStatus {
    ON,
    OFF,
    NOT_AVAILABLE,
    AVAILABLE_BUT_UNREPORTED,
    UNKNOWN;

    companion object {
        fun fromReports(videoHasHdr: Boolean?, outputActive: Boolean?): PlayerHdrStatus =
            when {
                videoHasHdr == null -> UNKNOWN
                !videoHasHdr -> NOT_AVAILABLE
                outputActive == null -> AVAILABLE_BUT_UNREPORTED
                outputActive -> ON
                else -> OFF
            }
    }
}

/** The display's live HDR status, independent of the active playback engine. */
internal fun View.hdrOutputStates(): Flow<Boolean?> = callbackFlow {
    val currentDisplay = display
    trySend(currentDisplay.isHdrOutputActive())
    if (
        currentDisplay == null ||
            Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
            !currentDisplay.isHdrSdrRatioAvailable
    ) {
        close()
        return@callbackFlow
    }

    val listener = Consumer<Display> { trySend(it.isHdrOutputActive()) }
    try {
        currentDisplay.registerHdrSdrRatioChangedListener(
            ContextCompat.getMainExecutor(context),
            listener,
        )
    } catch (_: IllegalStateException) {
        // The display can stop reporting the ratio before registration completes.
        trySend(currentDisplay.isHdrOutputActive())
        close()
        return@callbackFlow
    }
    trySend(currentDisplay.isHdrOutputActive())
    awaitClose { currentDisplay.unregisterHdrSdrRatioChangedListener(listener) }
}
    .distinctUntilChanged()

private fun Display?.isHdrOutputActive(): Boolean? {
    if (this == null || !isValid) return null
    // Display.isHdr requires API 26. The capabilities API covers the app's full SDK range.
    @Suppress("DEPRECATION") val supportedTypes = hdrCapabilities?.supportedHdrTypes
    if (supportedTypes?.isEmpty() == true) return false
    val ratio =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && isHdrSdrRatioAvailable)
            hdrSdrRatio
        else null
    return ratio?.takeIf { it.isFinite() && it >= 1f }?.let { it > 1f }
}
