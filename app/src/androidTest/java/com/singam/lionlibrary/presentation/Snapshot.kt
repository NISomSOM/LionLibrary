package com.singam.lionlibrary.presentation

import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File

internal fun ComposeTestRule.snapshot(name: String) {
    waitForIdle()
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val folder = File(instrumentation.targetContext.getExternalFilesDir(null), "reviewshots")
    folder.mkdirs()
    File(folder, "$name.png").outputStream().use { output ->
        check(
            instrumentation.uiAutomation
                .takeScreenshot()
                .compress(Bitmap.CompressFormat.PNG, 100, output)
        )
    }
}
