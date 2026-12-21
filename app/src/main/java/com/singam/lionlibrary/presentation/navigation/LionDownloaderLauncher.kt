package com.singam.lionlibrary.presentation.navigation

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import com.singam.lionlibrary.domain.model.LibraryQuery
import com.singam.lionlibrary.domain.model.MediaFilter

private const val DOWNLOADER_PACKAGE = "com.singam.liondownloader"
private const val DOWNLOADER_RELEASES = "https://github.com/NISomSOM/LionDownloader/releases"

private fun Context.downloaderPackages(): List<String> {
    val preview = "$DOWNLOADER_PACKAGE.preview"
    return if (packageName.endsWith(".preview")) listOf(preview, DOWNLOADER_PACKAGE)
    else listOf(DOWNLOADER_PACKAGE, preview)
}

internal fun Context.searchLionDownloader(query: LibraryQuery): Boolean {
    val title = query.text.trim()
    if (title.isEmpty()) return false
    val category =
        when (query.type) {
            MediaFilter.TV_SHOWS -> "tv"
            MediaFilter.ANIME -> "anime"
            MediaFilter.ALL,
            MediaFilter.MOVIES -> "movies"
        }
    return downloaderPackages().any { target ->
        // Only send the title to an edition that handles searches, never to a browser.
        tryStartActivity(
            Intent(Intent.ACTION_SEARCH)
                .setPackage(target)
                .putExtra(SearchManager.QUERY, title)
                .putExtra("category", category)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        )
    }
}

internal fun Context.openLionDownloader(): Boolean {
    for (target in downloaderPackages()) {
        val launch = packageManager.getLaunchIntentForPackage(target) ?: continue
        if (tryStartActivity(launch)) return true
    }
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
