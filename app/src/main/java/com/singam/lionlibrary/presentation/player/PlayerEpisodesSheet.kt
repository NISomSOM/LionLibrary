package com.singam.lionlibrary.presentation.player

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.singam.lionlibrary.R
import com.singam.lionlibrary.domain.model.Episode
import com.singam.lionlibrary.presentation.components.LocalArtwork
import com.singam.lionlibrary.ui.theme.LionLayout
import com.singam.lionlibrary.ui.theme.LionLibraryTheme
import com.singam.lionlibrary.ui.theme.LionTheme
import com.singam.lionlibrary.ui.theme.OrangeAccent
import com.singam.lionlibrary.ui.theme.cardEdge
import kotlinx.coroutines.launch

private val SheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
private val EpisodeCardWidth = 220.dp
private val EpisodeCardWidthTablet = 280.dp

/**
 * The show's episodes as one horizontal row, pulled up from the bottom of the player: season tabs
 * beside the title, the playing season open and scrolled to the playing episode. Dragging the sheet
 * down, the close button, the scrim or Back close it. Shows only; movies never open it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlayerEpisodesSheet(
    episodes: PlayerShowEpisodes,
    season: Int?,
    currentEpisodeId: Long,
    onSeasonSelect: (Int) -> Unit,
    onEpisodeClick: (Long) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val seasons = episodes.seasons
    val shownSeason = season?.takeIf { it in seasons } ?: seasons.firstOrNull()
    val inSeason = episodes.episodes.filter { it.seasonNumber == shownSeason }
    val listState = rememberLazyListState()
    // Opening a season shows its playing episode, or its first.
    LaunchedEffect(shownSeason, inSeason.size) {
        val index = inSeason.indexOfFirst { it.id == currentEpisodeId }.coerceAtLeast(0)
        if (inSeason.isNotEmpty()) listState.scrollToItem(index)
    }

    // Compose-internal drag offset: the sheet follows a downward drag and closes past a threshold.
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    val dismissPx = with(LocalDensity.current) { 96.dp.toPx() }
    val dragState = rememberDraggableState { delta ->
        scope.launch { offset.snapTo((offset.value + delta).coerceAtLeast(0f)) }
    }

    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .graphicsLayer { translationY = offset.value }
                .draggable(
                    state = dragState,
                    orientation = Orientation.Vertical,
                    onDragStopped = { velocity ->
                        if (offset.value > dismissPx || velocity > 1_500f) onDismiss()
                        else offset.animateTo(0f)
                    },
                ),
        shape = SheetShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = .96f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = .08f)),
        shadowElevation = 12.dp,
    ) {
        Column(
            Modifier.navigationBarsPadding()
                .displayCutoutPadding()
                .padding(top = 8.dp, bottom = 16.dp)
        ) {
            Box(
                Modifier.align(Alignment.CenterHorizontally)
                    .size(width = 36.dp, height = 4.dp)
                    .background(
                        MaterialTheme.colorScheme.onSurface.copy(alpha = .3f),
                        RoundedCornerShape(50),
                    )
            )
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.ui_episodes),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f)) {
                    if (seasons.size > 1) {
                        SeasonTabs(seasons, shownSeason, onSeasonSelect)
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.ui_close),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            val cardWidth = if (LionLayout.isTablet) EpisodeCardWidthTablet else EpisodeCardWidth
            LazyRow(
                state = listState,
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(inSeason, key = { it.id }) { episode ->
                    PlayerEpisodeCard(
                        episode = episode,
                        isPlaying = episode.id == currentEpisodeId,
                        progress =
                            if (episode.id in episodes.watchedIds) 1f
                            else episodes.progress[episode.id],
                        onClick = { onEpisodeClick(episode.id) },
                        modifier = Modifier.width(cardWidth),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeasonTabs(seasons: List<Int>, selected: Int?, onSeasonSelect: (Int) -> Unit) {
    val selectedIndex = seasons.indexOf(selected).coerceAtLeast(0)
    SecondaryScrollableTabRow(
        selectedTabIndex = selectedIndex,
        edgePadding = 0.dp,
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        divider = {},
        indicator = {
            TabRowDefaults.SecondaryIndicator(
                modifier = Modifier.tabIndicatorOffset(selectedIndex),
                color = MaterialTheme.colorScheme.primary,
            )
        },
    ) {
        seasons.forEachIndexed { index, number ->
            val isSelected = index == selectedIndex
            Tab(
                selected = isSelected,
                onClick = { onSeasonSelect(number) },
                text = {
                    Text(
                        stringResource(R.string.season_number, number),
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color =
                            if (isSelected) LionTheme.colors.onMedia
                            else LionTheme.colors.textSecondary,
                        maxLines = 1,
                    )
                },
            )
        }
    }
}

/** One episode: still with play icon and progress, title, number and runtime, short synopsis. */
@Composable
private fun PlayerEpisodeCard(
    episode: Episode,
    isPlaying: Boolean,
    progress: Float?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val radius = LionLayout.CardRadius
    Column(
        modifier
            .clip(RoundedCornerShape(radius))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(bottom = 4.dp)
    ) {
        Box(
            Modifier.fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(radius))
                .cardEdge(radius, LionTheme.colors)
                .then(
                    if (isPlaying)
                        Modifier.border(
                            2.dp,
                            MaterialTheme.colorScheme.primary,
                            RoundedCornerShape(radius),
                        )
                    else Modifier
                )
        ) {
            LocalArtwork(
                listOf(episode.thumbnailPath),
                episode.title,
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant),
                fallback = {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            "E${episode.episodeNumber}",
                            style = MaterialTheme.typography.titleLarge,
                            color = LionTheme.colors.textSecondary,
                        )
                    }
                },
            )
            if (isPlaying) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                ) {
                    Text(
                        stringResource(R.string.ui_now_playing),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            } else {
                Icon(
                    Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = LionTheme.colors.onMedia,
                    modifier =
                        Modifier.align(Alignment.BottomStart)
                            .padding(start = 8.dp, bottom = 8.dp)
                            .size(20.dp),
                )
            }
            val watched = progress ?: 0f
            if (watched > 0f) {
                Box(
                    Modifier.align(Alignment.BottomStart)
                        .fillMaxWidth(watched.coerceIn(0f, 1f))
                        .height(4.dp)
                        .background(OrangeAccent)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            episode.title?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.ui_episode_fallback_title, episode.episodeNumber),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = LionTheme.colors.onMedia,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            listOfNotNull(
                    if (episode.episodeEndNumber != null)
                        stringResource(
                            R.string.episode_range,
                            episode.seasonNumber,
                            episode.episodeNumber,
                            episode.episodeEndNumber,
                        )
                    else
                        stringResource(
                            R.string.episode_number,
                            episode.seasonNumber,
                            episode.episodeNumber,
                        ),
                    episode.runtime
                        ?.takeIf { it > 0 }
                        ?.let { stringResource(R.string.ui_runtime_minutes, it) },
                )
                .joinToString(" · "),
            style = MaterialTheme.typography.labelMedium,
            color = LionTheme.colors.textSecondary,
            maxLines = 1,
        )
        if (!episode.overview.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                episode.overview,
                style = MaterialTheme.typography.bodySmall,
                color = LionTheme.colors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private val previewEpisodes =
    (1..6).map { number ->
        Episode(
            id = number.toLong(),
            showId = 1,
            seasonNumber = if (number <= 4) 1 else 2,
            episodeNumber = number,
            title = "Episode title number $number",
            overview = "A short synopsis that runs over two lines in the episode card.",
            runtime = 22,
            airDate = null,
            thumbnailPath = null,
            filePath = "content://episode/$number",
        )
    }

@Preview(name = "Episodes sheet", widthDp = 800, heightDp = 360)
@Composable
private fun PlayerEpisodesSheetPreview() {
    LionLibraryTheme {
        Box(Modifier.fillMaxSize()) {
            PlayerEpisodesSheet(
                episodes =
                    PlayerShowEpisodes(
                        showId = 1,
                        episodes = previewEpisodes,
                        progress = mapOf(2L to .4f),
                        watchedIds = setOf(1L),
                    ),
                season = 1,
                currentEpisodeId = 2,
                onSeasonSelect = {},
                onEpisodeClick = {},
                onDismiss = {},
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}
