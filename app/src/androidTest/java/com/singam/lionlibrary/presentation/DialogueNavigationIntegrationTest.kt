package com.singam.lionlibrary.presentation

import androidx.core.content.FileProvider
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.inspector.MediaExtractorCompat
import androidx.test.platform.app.InstrumentationRegistry
import com.singam.lionlibrary.presentation.player.engine.AndroidDialogueNavigator
import com.singam.lionlibrary.presentation.player.engine.DialogueStep
import com.singam.lionlibrary.presentation.player.engine.MatroskaDialogueIndex
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Synthetic black frames with two subtitle tracks, one with a long gap between dialogues. */
@androidx.annotation.OptIn(UnstableApi::class)
class DialogueNavigationIntegrationTest {
    @Test fun matroskaSubtitles() = checkTrackTimes("mkv")

    @Test fun mp4TimedTextSkipsEmptySamples() = checkTrackTimes("mp4")

    private fun checkTrackTimes(extension: String) = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val navigator = AndroidDialogueNavigator(context)
        val folder = File(context.cacheDir, "playback-fixtures").apply { mkdirs() }
        val file = File(folder, "lines.$extension")
        try {
            instrumentation.context.assets.open("dialogue/${file.name}").use { input ->
                file.outputStream().use { input.copyTo(it) }
            }
            val uri =
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.playback-fixtures",
                    file,
                )
            if (extension == "mkv") {
                val index = MatroskaDialogueIndex()
                val reader = MediaExtractorCompat(index, DefaultDataSource.Factory(context))
                try {
                    reader.setDataSource(uri, 0L)
                    assertEquals(6100L, index.adjacent(uri, 0, 3450, DialogueStep.NEXT))
                    assertEquals(1000L, index.adjacent(uri, 0, 3970, DialogueStep.PREVIOUS))
                    assertEquals(5000L, index.adjacent(uri, 1, 22000, DialogueStep.LAST_STARTED))
                    assertEquals(27600L, index.adjacent(uri, 1, 22000, DialogueStep.NEXT))
                    assertNull(index.adjacent(uri, 0, 1000, DialogueStep.PREVIOUS))
                    assertNull(index.adjacent(uri, 0, 6900, DialogueStep.NEXT))
                    assertNull(index.adjacent(uri, 2, 1200, DialogueStep.NEXT))
                    assertNull(index.adjacent(android.net.Uri.EMPTY, 0, 1200, DialogueStep.NEXT))
                } finally {
                    reader.release()
                }
            }
            assertEquals(3450L, navigator.adjacent(uri, 0, 5500, DialogueStep.LAST_STARTED))
            assertEquals(6100L, navigator.adjacent(uri, 0, 5500, DialogueStep.NEXT))
            assertEquals(5000L, navigator.adjacent(uri, 1, 22000, DialogueStep.LAST_STARTED))
            assertEquals(27600L, navigator.adjacent(uri, 1, 22000, DialogueStep.NEXT))
            assertEquals(3450L, navigator.adjacent(uri, 0, 1500, DialogueStep.NEXT))
            assertEquals(6100L, navigator.adjacent(uri, 0, 3450, DialogueStep.NEXT))
            assertEquals(1000L, navigator.adjacent(uri, 0, 3970, DialogueStep.PREVIOUS))
            assertNull(navigator.adjacent(uri, 0, 6900, DialogueStep.NEXT))
            assertNull(navigator.adjacent(uri, 0, 1000, DialogueStep.PREVIOUS))
            assertEquals(5000L, navigator.adjacent(uri, 1, 1500, DialogueStep.NEXT))
            assertEquals(5000L, navigator.adjacent(uri, 1, 28000, DialogueStep.PREVIOUS))
            assertEquals(30250L, navigator.adjacent(uri, 1, 28000, DialogueStep.NEXT))
        } finally {
            file.delete()
        }
    }
}
