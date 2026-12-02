package com.singam.lionlibrary.presentation.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Build
import android.util.Rational
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Keeps the existing activity and video surface when the system shrinks the player window. */
internal class PlayerPictureInPicture(private val activity: Activity) {
    val supported =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

    var compact by mutableStateOf(activity.isInPictureInPictureMode)
        private set

    private var autoEnter = false
    private val fullscreenBounds = Rect()

    // With automatic entry, onPause can arrive before the system reports that PiP has started.
    // onStop still pauses if the activity actually becomes hidden or the mini player closes.
    val keepPlayingOnPause: Boolean
        get() =
            compact ||
                activity.isInPictureInPictureMode ||
                (autoEnter && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)

    fun updateAutoEnter(enabled: Boolean) {
        if (!supported || activity.isDestroyed || autoEnter == enabled) return
        autoEnter = enabled
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            activity.setPictureInPictureParams(params())
        }
    }

    fun enter(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || !supported || compact) return false
        return try {
            activity.enterPictureInPictureMode(params()).also { entered ->
                if (entered) compact = true
            }
        } catch (_: IllegalStateException) {
            false
        }
    }

    fun onUserLeaveHint() {
        // Android 12+ enters automatically with the system's Home gesture animation.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && autoEnter) enter()
    }

    fun onModeChanged(entered: Boolean) {
        compact = entered
    }

    fun onTransitionChanged(entering: Boolean) {
        compact = entering || activity.isInPictureInPictureMode
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun params(): PictureInPictureParams {
        if (!compact && !activity.isInPictureInPictureMode) {
            val bounds = Rect()
            if (activity.window.decorView.getGlobalVisibleRect(bounds)) fullscreenBounds.set(bounds)
        }
        return PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
            .apply {
                if (!fullscreenBounds.isEmpty) setSourceRectHint(fullscreenBounds)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setAutoEnterEnabled(autoEnter)
            }
            .build()
    }
}
