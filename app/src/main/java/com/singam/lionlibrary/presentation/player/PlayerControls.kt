package com.singam.lionlibrary.presentation.player

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.singam.lionlibrary.R
import com.singam.lionlibrary.ui.theme.LionLayout
import com.singam.lionlibrary.ui.theme.LionLibraryTheme

@Composable
internal fun PlayerTopLeading(
    clockTime: String,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(LionLayout.SpaceS),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerTonalIconButton(onClick = onBackClick) {
            Icon(
                Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.back),
            )
        }
        Text(
            text = clockTime,
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The lock toggle stays in the corner, with the other actions available while unlocked. */
@Composable
internal fun PlayerTopActions(
    isLocked: Boolean,
    isExternalLoading: Boolean,
    onInfoClick: () -> Unit,
    onLockClick: () -> Unit,
    onExternalClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onMinimizeClick: (() -> Unit)? = null,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(LionLayout.SpaceS)) {
        if (!isLocked) {
            if (onMinimizeClick != null) {
                PlayerTonalIconButton(onClick = onMinimizeClick) {
                    Icon(
                        Icons.Outlined.PictureInPictureAlt,
                        contentDescription = stringResource(R.string.player_minimize),
                    )
                }
            }
            PlayerTonalIconButton(onClick = onInfoClick) {
                Icon(Icons.Outlined.Info, contentDescription = stringResource(R.string.ui_info))
            }
            if (onExternalClick != null) {
                PlayerTonalIconButton(onClick = onExternalClick, enabled = !isExternalLoading) {
                    if (isExternalLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    } else {
                        Icon(
                            Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = stringResource(R.string.ui_open_external),
                        )
                    }
                }
            }
        }
        PlayerTonalIconButton(onClick = onLockClick) {
            Icon(
                imageVector = if (isLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                contentDescription =
                    stringResource(if (isLocked) R.string.ui_unlock else R.string.ui_lock),
            )
        }
    }
}

/**
 * Rewind, play/pause and forward in the middle of the video: large bare glyphs with no backing
 * disc, so the picture shows through and the play button reads as the focus.
 */
@Composable
internal fun PlayerCenterControls(
    isPlaying: Boolean,
    onRewindClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onForwardClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(56.dp),
    ) {
        IconButton(
            onClick = onRewindClick,
            colors = onVideoIconColors(),
            modifier = Modifier.size(64.dp),
        ) {
            Icon(
                Icons.Rounded.Replay10,
                contentDescription = stringResource(R.string.ui_rewind_10s),
                modifier = Modifier.size(48.dp),
            )
        }
        IconButton(
            onClick = onPlayPauseClick,
            colors = onVideoIconColors(),
            modifier = Modifier.size(88.dp),
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription =
                    stringResource(if (isPlaying) R.string.ui_pause else R.string.play),
                modifier = Modifier.size(80.dp),
            )
        }
        IconButton(
            onClick = onForwardClick,
            colors = onVideoIconColors(),
            modifier = Modifier.size(64.dp),
        ) {
            Icon(
                Icons.Rounded.Forward10,
                contentDescription = stringResource(R.string.ui_forward_10s),
                modifier = Modifier.size(48.dp),
            )
        }
    }
}

@Composable
private fun PlayerTonalIconButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    FilledTonalIconButton(
        onClick = onClick,
        enabled = enabled,
        colors =
            IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.scrim.copy(alpha = .45f),
                contentColor = MaterialTheme.colorScheme.onBackground,
            ),
        content = content,
    )
}

@Composable
private fun onVideoIconColors() =
    IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.onBackground)

@Preview(name = "Top actions")
@Composable
private fun TopActionsPreview() {
    LionLibraryTheme { PlayerTopActions(false, false, {}, {}, {}) }
}

@Preview(name = "Top actions, opening external")
@Composable
private fun TopActionsLoadingPreview() {
    LionLibraryTheme { PlayerTopActions(false, true, {}, {}, {}) }
}

@Preview(name = "Top actions, locked")
@Composable
private fun TopActionsLockedPreview() {
    LionLibraryTheme { PlayerTopActions(true, false, {}, {}, {}) }
}

@Preview(name = "Back and clock")
@Preview(name = "Back and clock, large text", widthDp = 152, fontScale = 2f)
@Composable
private fun TopLeadingPreview() {
    LionLibraryTheme { PlayerTopLeading("12:45PM", {}) }
}

@Preview(name = "Center, playing")
@Composable
private fun CenterPlayingPreview() {
    LionLibraryTheme { PlayerCenterControls(true, {}, {}, {}) }
}

@Preview(name = "Center, paused")
@Composable
private fun CenterPausedPreview() {
    LionLibraryTheme { PlayerCenterControls(false, {}, {}, {}) }
}
