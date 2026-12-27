package com.singam.lionlibrary.data

import android.app.Application
import android.content.Intent
import com.singam.lionlibrary.data.player.AndroidLaunchPlayerUseCase
import com.singam.lionlibrary.domain.model.MediaType
import com.singam.lionlibrary.presentation.player.ExternalPlaybackRouter
import com.singam.lionlibrary.testing.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ExternalPlaybackTest {
    @Test
    fun externalPlayerReceivesTheRequestedPositionAndReadGrant() = runTest {
        val settings = FakeSettingsRepository()
        val repo = FakeMediaRepository()
        val progress = FakeWatchProgressRepository()
        val router = ExternalPlaybackRouter(settings, repo, progress, AndroidLaunchPlayerUseCase())
        repo.items.value = mapOf(1L to media(1))
        repo.episodes.value = mapOf(2L to listOf(episode(3, 2, 1, 1)))
        progress.seed(1, 0, 15000)
        progress.seed(2, 3, 36000)
        assertNull(router.intentIfForced(MediaType.MOVIE, 1))
        settings.forceExternalPlayer.value = true
        val movie = checkNotNull(router.intentIfForced(MediaType.MOVIE, 1))
        assertEquals(Intent.ACTION_VIEW, movie.action)
        assertEquals("content://fixture/1.mkv", movie.dataString)
        assertTrue(movie.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertEquals(15000, movie.getIntExtra("position", -1))
        assertEquals(
            0,
            router
                .intentIfForced(MediaType.MOVIE, 1, fromStart = true)!!
                .getIntExtra("position", -1),
        )
        assertEquals(
            36000,
            router.intentIfForced(MediaType.TV_SHOW, 3)!!.getIntExtra("position", -1),
        )
        progress.seed(2, 3, 36000, completed = true)
        assertEquals(0, router.intentIfForced(MediaType.TV_SHOW, 3)!!.getIntExtra("position", -1))
    }
}
