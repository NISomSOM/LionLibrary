package com.singam.lionlibrary.ui

import android.app.Activity
import android.app.Application
import android.app.SearchManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.test.core.app.ApplicationProvider
import com.singam.lionlibrary.domain.model.LibraryQuery
import com.singam.lionlibrary.domain.model.MediaFilter
import com.singam.lionlibrary.presentation.navigation.openLionDownloader
import com.singam.lionlibrary.presentation.navigation.searchLionDownloader
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class LionDownloaderLauncherTest {
    private val app = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun searchSendsOnlyTheTrimmedTitleAndCategoryToTheMatchingEdition() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val target =
            if (activity.packageName.endsWith(".preview")) "com.singam.liondownloader.preview"
            else "com.singam.liondownloader"
        for ((type, category) in
            listOf(
                MediaFilter.ALL to "movies",
                MediaFilter.MOVIES to "movies",
                MediaFilter.TV_SHOWS to "tv",
                MediaFilter.ANIME to "anime",
            )) {
            assertTrue(
                activity.searchLionDownloader(
                    LibraryQuery(text = "  காதல் & Co. #2  ", type = type)
                )
            )
            val intent = shadowOf(activity).nextStartedActivity
            assertEquals(Intent.ACTION_SEARCH, intent.action)
            assertEquals(target, intent.`package`)
            assertEquals("காதல் & Co. #2", intent.getStringExtra(SearchManager.QUERY))
            assertEquals(category, intent.getStringExtra("category"))
        }
        assertFalse(activity.searchLionDownloader(LibraryQuery(text = "   ")))
        assertNull(shadowOf(activity).nextStartedActivity)
    }

    @Test
    fun opensInstalledDownloadersLauncherActivity() {
        val packageName = "com.singam.liondownloader"
        val launcher = ComponentName(packageName, "$packageName.MainActivity")
        shadowOf(app.packageManager).apply {
            addActivityIfNotPresent(launcher)
            addIntentFilterForActivity(
                launcher,
                IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) },
            )
        }

        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        assertTrue(activity.openLionDownloader())
        assertEquals(launcher, shadowOf(activity).nextStartedActivity.component)
    }

    @Test
    fun opensGithubReleasesWhenDownloaderIsMissing() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        assertTrue(activity.openLionDownloader())
        val intent = shadowOf(activity).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("https://github.com/NISomSOM/LionDownloader/releases", intent.dataString)
    }
}
