package com.singam.lionlibrary.presentation

import android.app.Application
import android.net.Uri
import com.singam.lionlibrary.presentation.player.engine.AndroidDialogueNavigator
import com.singam.lionlibrary.presentation.player.engine.DialogueStep
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DialogueNavigatorTest {
    private val context = RuntimeEnvironment.getApplication()
    private val navigator = AndroidDialogueNavigator(context)

    private fun subtitle(extension: String, content: String): Uri {
        val file = File(context.cacheDir, "dialogue.$extension")
        file.writeText(content.trimIndent() + "\n")
        return Uri.fromFile(file)
    }

    @Test
    fun skipsCurrentLineAndStopsAtBoundaries() = runBlocking {
        val uri =
            subtitle(
                "srt",
                """
            1
            00:00:01,000 --> 00:00:02,900
            First

            2
            00:00:03,450 --> 00:00:05,000
            Second
            line

            3
            00:00:06,100 --> 00:00:08,000
            Third
        """,
            )
        assertNull(navigator.adjacent(uri, null, 600, DialogueStep.LAST_STARTED))
        assertEquals(1000L, navigator.adjacent(uri, null, 600, DialogueStep.NEXT))
        assertEquals(3450L, navigator.adjacent(uri, null, 5700, DialogueStep.LAST_STARTED))
        assertEquals(6100L, navigator.adjacent(uri, null, 5700, DialogueStep.NEXT))
        assertEquals(6100L, navigator.adjacent(uri, null, 9000, DialogueStep.LAST_STARTED))
        assertNull(navigator.adjacent(uri, null, 9000, DialogueStep.NEXT))
        assertNull(navigator.adjacent(uri, null, 1900, DialogueStep.PREVIOUS))
        assertEquals(3450L, navigator.adjacent(uri, null, 1000, DialogueStep.NEXT))
        assertEquals(1000L, navigator.adjacent(uri, null, 3970, DialogueStep.PREVIOUS))
        assertEquals(6100L, navigator.adjacent(uri, null, 3450, DialogueStep.NEXT))
        assertNull(navigator.adjacent(uri, null, 6100, DialogueStep.NEXT))
    }

    @Test
    fun switchingSidecarDiscardsPreviousTimestamps() = runBlocking {
        val vtt =
            subtitle(
                "vtt",
                """
            WEBVTT

            00:01.000 --> 00:03.000
            First

            00:04.250 --> 00:05.000
            Second
        """,
            )
        val ass =
            subtitle(
                "ass",
                """
            [Script Info]
            ScriptType: v4.00+
            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:01.00,0:00:03.00,Default,,0,0,0,,First
            Dialogue: 0,0:00:07.90,0:00:09.00,Default,,0,0,0,,Second
        """,
            )
        assertEquals(4250L, navigator.adjacent(vtt, null, 1800, DialogueStep.NEXT))
        assertEquals(7900L, navigator.adjacent(ass, null, 1800, DialogueStep.NEXT))
    }
}
