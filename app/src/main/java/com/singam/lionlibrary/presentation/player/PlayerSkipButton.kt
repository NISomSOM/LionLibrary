package com.singam.lionlibrary.presentation.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.singam.lionlibrary.R
import com.singam.lionlibrary.domain.model.SkipSegmentType
import com.singam.lionlibrary.ui.theme.LionLibraryTheme

/**
 * "Skip recap" / "Skip intro" / "Skip credits" pill in the brand accent; a 48 dp target with its
 * own label. With a [countdown] the pill starts as a dark track that fills with the accent from the
 * left until the player skips by itself; the fill pauses whenever the countdown stops running.
 */
@Composable
internal fun PlayerSkipButton(
    type: SkipSegmentType,
    countdown: SkipCountdown?,
    onSkipClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label =
        stringResource(
            when (type) {
                SkipSegmentType.RECAP -> R.string.skip_recap
                SkipSegmentType.INTRO -> R.string.skip_intro
                SkipSegmentType.CREDITS -> R.string.skip_credits
            }
        )
    val description =
        stringResource(
            when (type) {
                SkipSegmentType.RECAP -> R.string.cd_skip_recap
                SkipSegmentType.INTRO -> R.string.cd_skip_intro
                SkipSegmentType.CREDITS -> R.string.cd_skip_credits
            }
        )
    val autoState = stringResource(R.string.skip_auto_state)
    val accent = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f)
    val progress = remember { Animatable(if (countdown == null) 1f else 0f) }
    LaunchedEffect(countdown) {
        if (countdown == null) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        val total = countdown.totalMs.coerceAtLeast(1)
        progress.snapTo((countdown.elapsedMs.toFloat() / total).coerceIn(0f, 1f))
        if (countdown.isRunning) {
            val remaining = (total - countdown.elapsedMs).coerceAtLeast(0).toInt()
            progress.animateTo(1f, tween(durationMillis = remaining, easing = LinearEasing))
        }
    }
    val shape = ButtonDefaults.shape
    Button(
        onClick = onSkipClick,
        shape = shape,
        modifier =
            modifier
                .heightIn(min = 48.dp)
                .widthIn(max = 280.dp)
                .semantics {
                    contentDescription = description
                    if (countdown != null) stateDescription = autoState
                }
                .clip(shape)
                // Read in the draw phase only, so the filling bar never recomposes the button.
                .drawBehind {
                    drawRect(track)
                    drawRect(accent, size = Size(size.width * progress.value, size.height))
                },
        colors =
            ButtonDefaults.buttonColors(
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        contentPadding = PaddingValues(start = 16.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Icon(Icons.Rounded.SkipNext, contentDescription = null, Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Preview(name = "Skip intro")
@Composable
private fun PlayerSkipIntroPreview() {
    LionLibraryTheme { PlayerSkipButton(SkipSegmentType.INTRO, null, onSkipClick = {}) }
}

@Preview(name = "Skip recap, counting down")
@Composable
private fun PlayerSkipRecapCountdownPreview() {
    LionLibraryTheme {
        PlayerSkipButton(
            SkipSegmentType.RECAP,
            SkipCountdown(segmentStartMs = 0, elapsedMs = 1_600, isRunning = false),
            onSkipClick = {},
        )
    }
}

@Preview(name = "Skip credits")
@Composable
private fun PlayerSkipCreditsPreview() {
    LionLibraryTheme { PlayerSkipButton(SkipSegmentType.CREDITS, null, onSkipClick = {}) }
}

@Preview(name = "Skip intro, large font", fontScale = 2f)
@Composable
private fun PlayerSkipLargeFontPreview() {
    LionLibraryTheme { PlayerSkipButton(SkipSegmentType.INTRO, null, onSkipClick = {}) }
}
