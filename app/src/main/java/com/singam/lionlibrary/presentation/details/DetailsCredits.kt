package com.singam.lionlibrary.presentation.details

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.singam.lionlibrary.R
import com.singam.lionlibrary.domain.model.CastMember
import com.singam.lionlibrary.ui.theme.LionLayout
import com.singam.lionlibrary.ui.theme.LionLibraryTheme
import com.singam.lionlibrary.ui.theme.LionTheme
import com.singam.lionlibrary.ui.theme.cardEdge

@Composable
internal fun CastCreditsRow(
    cast: List<CastMember>,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    onPersonClick: ((String) -> Unit)? = null,
) {
    if (cast.isEmpty()) return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LionLayout.SpaceS)) {
        Row(
            modifier = Modifier.padding(horizontal = LionLayout.DetailGutter),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.details_cast),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            IconButton(onClick = onToggle) {
                Icon(
                    imageVector =
                        if (expanded) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                    contentDescription =
                        stringResource(
                            if (expanded) R.string.details_hide_cast else R.string.details_show_cast
                        ),
                )
            }
        }
        if (!expanded) return@Column

        val colors = MaterialTheme.colorScheme
        val glassTint = lerp(colors.surfaceVariant, colors.onSurface, .12f)
        val glassFill =
            Brush.verticalGradient(
                listOf(glassTint.copy(alpha = .62f), glassTint.copy(alpha = .46f))
            )
        val shape = RoundedCornerShape(LionLayout.CardRadius)
        LazyRow(
            contentPadding = PaddingValues(horizontal = LionLayout.DetailGutter),
            horizontalArrangement = Arrangement.spacedBy(LionLayout.ItemGap),
        ) {
            items(cast) { member ->
                Surface(
                    modifier =
                        Modifier.widthIn(
                                min = LionLayout.PosterWidth,
                                max = LionLayout.PosterWidthTablet,
                            )
                            .clip(shape)
                            .cardEdge(LionLayout.CardRadius, LionTheme.colors)
                            .background(glassFill)
                            .then(
                                if (onPersonClick == null) Modifier
                                else
                                    Modifier.clickable(role = Role.Button) {
                                        onPersonClick(member.name)
                                    }
                            ),
                    shape = shape,
                    color = Color.Transparent,
                    contentColor = colors.onSurface,
                ) {
                    Column(
                        modifier = Modifier.padding(LionLayout.SpaceM),
                        verticalArrangement = Arrangement.spacedBy(LionLayout.SpaceXs),
                    ) {
                        // Offscreen cards must measure to the same height, even without a role.
                        Text(
                            member.name,
                            style = MaterialTheme.typography.titleSmall,
                            minLines = 2,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            member.character.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            minLines = 2,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Preview
@Composable
private fun CollapsedCastCreditsPreview() = CastCreditsPreview(expanded = false)

@Preview @Composable private fun ExpandedCastCreditsPreview() = CastCreditsPreview(expanded = true)

@Composable
private fun CastCreditsPreview(expanded: Boolean) {
    LionLibraryTheme {
        CastCreditsRow(
            cast =
                listOf(CastMember("Maya Rao", "Detective Mira"), CastMember("Ravi Shah", "Arun")),
            expanded = expanded,
            onToggle = {},
        )
    }
}
