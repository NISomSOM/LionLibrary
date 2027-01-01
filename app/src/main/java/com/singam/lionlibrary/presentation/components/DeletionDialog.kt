package com.singam.lionlibrary.presentation.components

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.singam.lionlibrary.R
import com.singam.lionlibrary.presentation.common.DeletionUiState

@Composable
fun DeletionDialog(
    state: DeletionUiState,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.preparing) {
        AlertDialog(
            onDismissRequest = onDismiss,
            modifier = modifier,
            title = { Text(stringResource(R.string.delete_preparing)) },
            text = { LinearProgressIndicator(Modifier.fillMaxWidth()) },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.delete_cancel)) }
            },
        )
        return
    }
    val preview = state.preview ?: return
    val treeUri = preview.libraryTreeUri
    if (treeUri != null && !state.deleting) {
        val resolver = LocalContext.current.contentResolver
        val tree = remember(treeUri) { treeUri.toUri() }
        fun canWrite() =
            resolver.persistedUriPermissions.any { it.uri == tree && it.isWritePermission }
        var writable by remember(preview.token) { mutableStateOf(canWrite()) }
        if (!writable) {
            key(preview.token) {
                val folder = preview.location.substringBefore('/')
                var error by remember { mutableStateOf<Int?>(null) }
                val picker =
                    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) {
                        chosen ->
                        when {
                            chosen == null -> onDismiss()
                            chosen != tree -> error = R.string.delete_access_wrong
                            else -> {
                                try {
                                    resolver.takePersistableUriPermission(
                                        tree,
                                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                                    )
                                    writable = canWrite()
                                    if (!writable) error = R.string.delete_access_denied
                                } catch (_: SecurityException) {
                                    error = R.string.delete_access_denied
                                }
                            }
                        }
                    }
                // A folder grant is never a deletion confirmation.
                AlertDialog(
                    modifier = modifier,
                    onDismissRequest = onDismiss,
                    title = { Text(stringResource(R.string.delete_access_title, folder)) },
                    text = {
                        Column(
                            Modifier.verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(stringResource(R.string.delete_access_body, folder))
                            error?.let {
                                Text(
                                    stringResource(it, folder),
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                try {
                                    picker.launch(
                                        DocumentsContract.buildDocumentUriUsingTree(
                                            tree,
                                            DocumentsContract.getTreeDocumentId(tree),
                                        )
                                    )
                                } catch (_: ActivityNotFoundException) {
                                    error = R.string.delete_access_denied
                                }
                            }
                        ) {
                            Text(stringResource(R.string.delete_access_choose))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.delete_cancel))
                        }
                    },
                )
            }
            return
        }
    }
    val haptics = LocalHapticFeedback.current
    AlertDialog(
        onDismissRequest = { if (!state.deleting) onDismiss() },
        modifier = modifier,
        title = {
            Text(
                stringResource(
                    if (preview.isFolder) R.string.delete_folder_confirm
                    else R.string.delete_file_confirm
                )
            )
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(preview.title, style = MaterialTheme.typography.titleMedium)
                Text(preview.location, style = MaterialTheme.typography.bodyMedium)
                Text(
                    if (preview.isFolder)
                        pluralStringResource(
                            R.plurals.delete_folder_warning,
                            preview.fileCount,
                            preview.fileCount,
                        )
                    else stringResource(R.string.delete_file_warning)
                )
                if (preview.combinedEpisode) Text(stringResource(R.string.delete_combined_warning))
                if (state.deleting) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    onConfirm()
                },
                enabled = !state.deleting,
                colors =
                    ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Text(
                    stringResource(
                        if (state.deleting) R.string.delete_in_progress
                        else if (preview.isFolder) R.string.delete_folder_button
                        else R.string.delete_file_button
                    )
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !state.deleting) {
                Text(stringResource(R.string.delete_cancel))
            }
        },
    )
}
