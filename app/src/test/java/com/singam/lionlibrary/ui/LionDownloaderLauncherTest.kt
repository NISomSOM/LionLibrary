package com.singam.lionlibrary.ui

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.ResolveInfo
import androidx.test.core.app.ApplicationProvider
import com.singam.lionlibrary.presentation.navigation.openLionDownloader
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
    fun opensInstalledDownloadersLauncherActivity() {
        val packageName = "com.singam.liondownloader"
        val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val activityInfo =
            ActivityInfo().apply {
                this.packageName = packageName
                name = "$packageName.MainActivity"
            }
        val resolveInfo =
            ResolveInfo().apply {
                this.activityInfo = activityInfo
                filter =
                    IntentFilter(Intent.ACTION_MAIN).apply {
                        addCategory(Intent.CATEGORY_LAUNCHER)
                    }
            }
        shadowOf(app.packageManager)
            .addResolveInfoForIntent(Intent(launch).setPackage(packageName), resolveInfo)

        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        assertTrue(activity.openLionDownloader())
        assertEquals(packageName, shadowOf(activity).nextStartedActivity.component?.packageName)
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
