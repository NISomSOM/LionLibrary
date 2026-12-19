package com.singam.lionlibrary.presentation.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/** Leave taps, keyboard and accessibility clicks to the Material button. */
@Composable
internal fun Modifier.repeatOnHold(enabled: Boolean, onStep: () -> Unit): Modifier {
    val step by rememberUpdatedState(onStep)
    return pointerInput(enabled) {
        if (!enabled) return@pointerInput
        awaitEachGesture {
            awaitFirstDown(pass = PointerEventPass.Initial)
            var repeating = false
            while (true) {
                val finished =
                    withTimeoutOrNull(if (repeating) 60L else 350L) {
                        val up = waitForUpOrCancellation(PointerEventPass.Initial)
                        // Prevent the button from adding a final click after a hold.
                        if (repeating) up?.consume()
                        true
                    }
                if (finished == true) break
                repeating = true
                step()
            }
        }
    }
}
