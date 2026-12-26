package com.singam.lionlibrary.ui

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.singam.lionlibrary.presentation.player.FilmstripSession
import com.singam.lionlibrary.presentation.player.FrameRow
import com.singam.lionlibrary.presentation.player.formatTime
import com.singam.lionlibrary.ui.theme.LionLibraryTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "mdpi")
class FilmstripRowTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun fixedCellsFinishLoadingAndMoveWithoutRestarting() {
        val strip = FilmstripSession(10_000, false)
        val loads = mutableListOf<Long>()
        val jobs = mutableListOf<Job>()
        compose.setContent {
            LionLibraryTheme {
                // Four cells across, one second per cell, with two extra cells on each side.
                Box(Modifier.requiredWidth(256.dp)) {
                    FrameRow(
                        strip,
                        30_000,
                        { ms ->
                            loads.add(ms)
                            jobs.add(currentCoroutineContext().job)
                            null
                        },
                        {},
                    )
                }
            }
        }
        fun x() = compose.onNodeWithText(formatTime(10_000)).fetchSemanticsNode().positionInRoot.x
        val start = x()
        compose.runOnIdle {
            assertEquals((6L..14L).map { it * 1000 }, loads.sorted())
            assertTrue(jobs.all { it.isCompleted })
            strip.selected = 10_250
        }
        assertEquals(start - 16f, x(), .5f)
        compose.runOnIdle {
            assertEquals(9, loads.size)
            strip.selected = 10_500
        }
        compose.runOnIdle {
            assertEquals(10, loads.size)
            assertEquals(15_000L, loads.last())
            assertTrue(jobs.all { it.isCompleted })
        }
    }

    @Test
    fun onlyTheDepartingCellCancelsItsPendingLoad() {
        val strip = FilmstripSession(30_000, false)
        val cancelled = mutableListOf<Long>()
        compose.setContent {
            LionLibraryTheme {
                Box(Modifier.requiredWidth(256.dp)) {
                    FrameRow(
                        strip,
                        30_000,
                        { ms ->
                            try {
                                awaitCancellation()
                            } finally {
                                cancelled.add(ms)
                            }
                        },
                        {},
                    )
                }
            }
        }
        compose.runOnIdle { strip.selected = 25_000 }
        // The final cell samples the last playable millisecond.
        compose.runOnIdle { assertEquals(listOf(29_999L), cancelled) }
    }
}
