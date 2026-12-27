package com.singam.lionlibrary.presentation.common

import com.singam.lionlibrary.domain.model.DataError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal class StorageActions(
    private val scope: CoroutineScope,
    private val onError: suspend (UiText) -> Unit,
) {
    fun launch(action: suspend () -> Unit) = scope.launch { run(action) }

    suspend fun run(action: suspend () -> Unit) {
        try {
            action()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            onError(DataError.STORAGE.toUiText())
        }
    }
}
