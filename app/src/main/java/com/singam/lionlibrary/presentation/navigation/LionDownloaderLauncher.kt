package com.singam.lionlibrary.presentation.navigation

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

private const val DOWNLOADER_PACKAGE = "com.singam.liondownloader"
private const val DOWNLOADER_RELEASES = "https://github.com/NISomSOM/LionDownloader/releases"

internal fun Context.openLionDownloader(): Boolean {
    val launch = packageManager.getLaunchIntentForPackage(DOWNLOADER_PACKAGE)
    if (launch != null && tryStartActivity(launch)) return true
    return tryStartActivity(Intent(Intent.ACTION_VIEW, DOWNLOADER_RELEASES.toUri()))
}

private fun Context.tryStartActivity(intent: Intent): Boolean =
    try {
        startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
