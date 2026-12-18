package com.singam.lionlibrary.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.singam.lionlibrary.R
import com.singam.lionlibrary.domain.model.MediaItem
import com.singam.lionlibrary.presentation.navigation.LocalPosterTapOrigin
import com.singam.lionlibrary.presentation.navigation.PosterSharedElementKey
import com.singam.lionlibrary.presentation.navigation.posterCardSharedBounds
import com.singam.lionlibrary.ui.theme.LionLayout
import com.singam.lionlibrary.ui.theme.LionTheme
import com.singam.lionlibrary.ui.theme.cardEdge

/**
 * [sharedShelf] names the shelf or grid this card sits in. With it, the poster is shared with the
 * Details page a tap opens: it flies out of this card to the top of the page and back.
 * [reserveCaptionSpace] keeps horizontal shelves the same height as different cards enter view.
 */
@Composable
fun MediaCard(
    mediaItem: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleWatchlist: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    sharedShelf: String? = null,
    reserveCaptionSpace: Boolean = false,
    localFileLabel: String? = null,
) {
    val haptics = LocalHapticFeedback.current
    val tapOrigin = LocalPosterTapOrigin.current
    val longPress = rememberLongPressSource()
    val posterPath = mediaItem.posterPath
    val flightKey =
        if (tapOrigin != null && sharedShelf != null && posterPath != null) {
            remember(mediaItem.id, sharedShelf) {
                PosterSharedElementKey(mediaItem.id, sharedShelf)
            }
        } else null
    val flightModifier =
        if (flightKey == null) Modifier
        else
            Modifier.onGloballyPositioned {
                    tapOrigin?.onCardPlaced(flightKey, Rect(it.positionInRoot(), it.size.toSize()))
                }
                .then(posterCardSharedBounds(mediaItem.id, sharedShelf))
    Column(
        modifier
            .width(LionLayout.posterCardWidth)
            .combinedClickable(
                interactionSource = null,
                indication = PosterPress,
                onClick = {
                    // A finger down is often the beginning of a fling. Defer Details
                    // work until the gesture has actually resolved to a click.
                    if (flightKey != null && posterPath != null) {
                        tapOrigin?.onCardTapped(
                            flightKey.origin,
                            posterPath,
                            tapOrigin.cardBoundsOf(flightKey)?.size,
                        )
                    }
                    onClick()
                },
                onLongClick =
                    onLongClick?.let { handler ->
                        {
                            longPress.capture()
                            handler()
                        }
                    },
            )
    ) {
        Box(
            Modifier.fillMaxWidth()
                .aspectRatio(2f / 3f)
                .then(longPress.modifier)
                .then(flightModifier)
                .clip(RoundedCornerShape(LionLayout.CardRadius))
                .cardEdge(LionLayout.CardRadius, LionTheme.colors)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            LocalArtwork(
                listOf(mediaItem.posterPath, mediaItem.backdropPath),
                null,
                Modifier.fillMaxSize(),
                fallback = {
                    Icon(
                        Icons.Outlined.Movie,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .4f),
                        modifier = Modifier.size(36.dp),
                    )
                },
            )
            if (mediaItem.isUnidentified) {
                Surface(
                    Modifier.align(Alignment.BottomStart).padding(8.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = .95f),
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Text(
                        localFileLabel ?: stringResource(R.string.local_file),
                        Modifier.padding(6.dp),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            onToggleWatchlist?.let { toggle ->
                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(
                            if (mediaItem.isWatchlisted) HapticFeedbackType.ToggleOff
                            else HapticFeedbackType.ToggleOn
                        )
                        toggle()
                    },
                    modifier = Modifier.align(Alignment.TopEnd),
                ) {
                    Icon(
                        if (mediaItem.isWatchlisted) Icons.Filled.Bookmark
                        else Icons.Outlined.BookmarkBorder,
                        modifier =
                            Modifier.size(LionLayout.BookmarkBadge)
                                .background(
                                    MaterialTheme.colorScheme.scrim.copy(alpha = .65f),
                                    CircleShape,
                                )
                                .padding((LionLayout.BookmarkBadge - LionLayout.BookmarkGlyph) / 2),
                        contentDescription =
                            stringResource(
                                if (mediaItem.isWatchlisted) R.string.remove_watchlist
                                else R.string.add_watchlist
                            ),
                        tint =
                            if (mediaItem.isWatchlisted) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
        }
        Text(
            mediaItem.title,
            Modifier.padding(top = LionLayout.CaptionGap),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onBackground,
            minLines = if (reserveCaptionSpace) 2 else 1,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        val year = mediaItem.year?.toString()
        if (year != null || reserveCaptionSpace) {
            Text(
                year.orEmpty(),
                Modifier.padding(top = 2.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
