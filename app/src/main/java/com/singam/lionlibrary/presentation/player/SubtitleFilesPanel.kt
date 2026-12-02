package com.singam.lionlibrary.presentation.player

import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.singam.lionlibrary.R
import com.singam.lionlibrary.domain.repository.SubtitleError
import com.singam.lionlibrary.presentation.components.SubtitleKeyForm

@Composable
internal fun SubtitleFilesPanel(
    state: PlayerSubtitleFiles,
    title: String,
    onAction: (PlayerAction) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showSaved by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable(title) { mutableStateOf(title) }
    var language by rememberSaveable { mutableStateOf("EN") }
    var editKey by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    var pickingFolder by rememberSaveable { mutableStateOf(false) }
    val folderPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) {
            pickingFolder = false
            onAction(PlayerAction.SubtitleFolderPicked(it?.toString()))
        }
    val canSearch = !state.working && query.isNotBlank() && isSubtitleLanguage(language.trim())
    val search = {
        if (canSearch) {
            focus.clearFocus()
            onAction(PlayerAction.SearchSubtitles(query, language))
        }
    }

    PanelSurface(modifier) {
        PanelHeader(stringResource(R.string.subtitle_files_title), onBack, back = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !showSaved,
                onClick = { showSaved = false },
                label = { Text(stringResource(R.string.subtitle_online_tab)) },
            )
            FilterChip(
                selected = showSaved,
                onClick = { showSaved = true },
                label = { Text(stringResource(R.string.subtitle_saved_tab)) },
            )
        }
        if (state.working) LinearProgressIndicator(Modifier.fillMaxWidth())
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            state.error?.let { error ->
                item(key = "error") {
                    val message =
                        when (error) {
                            SubtitleError.API_KEY -> R.string.subtitle_error_key
                            SubtitleError.RATE_LIMIT -> R.string.subtitle_error_rate
                            SubtitleError.NETWORK -> R.string.subtitle_error_network
                            SubtitleError.DOWNLOAD -> R.string.subtitle_error_download
                            SubtitleError.STORAGE -> R.string.subtitle_error_storage
                            SubtitleError.FOLDER_SELECTION -> R.string.subtitle_error_wrong_folder
                        }
                    Text(
                        stringResource(message),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            if (showSaved) {
                if (state.saved.isEmpty() && !state.working)
                    item { Text(stringResource(R.string.subtitle_saved_empty)) }
                items(state.saved, key = { it.uri }) { file ->
                    TrackRow(
                        title = file.label,
                        detail = file.name.substringAfterLast('.').uppercase(),
                        chip = null,
                        isSelected = file.uri == state.selectedUri,
                        enabled = !state.working,
                        onClick = { onAction(PlayerAction.SelectSubtitleFile(file)) },
                    )
                }
            } else if (state.configured != null) {
                if (state.configured == false || editKey) {
                    item(key = "key") {
                        SubtitleKeyForm(
                            configured = state.configured,
                            enabled = !state.working,
                            onSave = {
                                focus.clearFocus()
                                editKey = false
                                onAction(PlayerAction.SetSubtitleApiKey(it))
                            },
                        )
                    }
                } else {
                    item(key = "search") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it.take(240) },
                                label = { Text(stringResource(R.string.subtitle_search_title)) },
                                enabled = !state.working,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { search() }),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = language,
                                onValueChange = { language = it.take(6) },
                                label = { Text(stringResource(R.string.subtitle_search_language)) },
                                enabled = !state.working,
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = search,
                                    enabled = canSearch,
                                ) {
                                    Text(stringResource(R.string.subtitle_search))
                                }
                                if (state.error == SubtitleError.API_KEY) {
                                    TextButton(
                                        onClick = { editKey = true },
                                        enabled = !state.working,
                                    ) {
                                        Text(stringResource(R.string.subtitle_change_key))
                                    }
                                }
                            }
                        }
                    }
                    if (state.results?.isEmpty() == true)
                        item { Text(stringResource(R.string.subtitle_search_empty)) }
                    items(state.results.orEmpty(), key = { it.path }) { result ->
                        TrackRow(
                            title = result.release,
                            detail =
                                listOfNotNull(
                                        result.fileName?.takeUnless {
                                            it.substringBeforeLast('.')
                                                .equals(result.release, ignoreCase = true)
                                        },
                                        listOfNotNull(
                                                PlayerFormatting.languageName(result.language)
                                                    ?: result.language,
                                                stringResource(R.string.subtitle_hearing_impaired)
                                                    .takeIf { result.hearingImpaired },
                                            )
                                            .joinToString(" · "),
                                    )
                                    .joinToString("\n"),
                            chip = stringResource(R.string.subtitle_download),
                            isSelected = false,
                            enabled = !state.working,
                            detailLines = 2,
                            onClick = { onAction(PlayerAction.DownloadSubtitle(result)) },
                        )
                    }
                }
            }
        }
    }
    val folder = state.writeFolder
    if (folder != null && !pickingFolder) {
        val cancel = { onAction(PlayerAction.SubtitleFolderPicked(null)) }
        AlertDialog(
            onDismissRequest = cancel,
            title = { Text(stringResource(R.string.subtitle_folder_permission)) },
            text = {
                Text(stringResource(R.string.subtitle_folder_permission_message, folder.name))
            },
            dismissButton = {
                TextButton(onClick = cancel) { Text(stringResource(R.string.cancel)) }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val tree = folder.uri.toUri()
                        pickingFolder = true
                        folderPicker.launch(
                            DocumentsContract.buildDocumentUriUsingTree(
                                tree,
                                DocumentsContract.getTreeDocumentId(tree),
                            )
                        )
                    }
                ) {
                    Text(stringResource(R.string.subtitle_choose_folder))
                }
            },
        )
    }
}
