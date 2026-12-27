package com.singam.lionlibrary.presentation.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.singam.lionlibrary.R
import com.singam.lionlibrary.domain.model.MediaItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LibraryEpisodesSheet(
    card: MediaItem,
    episodes: List<MediaItem>,
    onOpen: (MediaItem) -> Unit,
    onOptions: (MediaItem) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(card.title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, stringResource(R.string.ui_close))
            }
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
            if (!card.isUnidentified) {
                item {
                    EpisodeRow(stringResource(R.string.ui_view_details), card, onOpen, onOptions)
                }
            }
            items(episodes, key = { it.id }) { file ->
                val season = file.sourceSeason
                val start = file.sourceEpisode
                val end = file.sourceEpisodeEnd
                val label =
                    when {
                        season == null || start == null -> file.title
                        end != null -> stringResource(R.string.episode_range, season, start, end)
                        else -> stringResource(R.string.episode_number, season, start)
                    }
                val caption = remember(file) { episodeCaption(file) }
                EpisodeRow(label, file, onOpen, onOptions, caption?.takeUnless { it == label })
            }
        }
    }
}

@Composable
private fun EpisodeRow(
    label: String,
    item: MediaItem,
    onOpen: (MediaItem) -> Unit,
    onOptions: (MediaItem) -> Unit,
    caption: String? = null,
) {
    ListItem(
        modifier = Modifier.clickable { onOpen(item) },
        supportingContent = caption?.let { { Text(it) } },
        trailingContent = {
            IconButton(onClick = { onOptions(item) }) {
                Icon(Icons.Filled.MoreVert, stringResource(R.string.media_options))
            }
        },
    ) {
        Text(label)
    }
}

// The scanner may only store "Show S1E2". For external storage, the document ID also
// contains the filename, which often has the actual episode name after the number.
private fun episodeCaption(file: MediaItem): String? {
    val token = episodeToken.find(file.title) ?: return file.title
    val suffix = file.title.drop(token.range.last + 1).trimStart(' ', '.', '-', '_')
    if (suffix.isNotBlank()) return suffix
    val uri = file.filePath?.toUri() ?: return null
    if (uri.authority != "com.android.externalstorage.documents") return null
    val name = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: return null
    val code = episodeToken.find(name) ?: return null
    return name.drop(code.range.last + 1).trimStart(' ', '.', '-', '_').ifBlank { null }
}
