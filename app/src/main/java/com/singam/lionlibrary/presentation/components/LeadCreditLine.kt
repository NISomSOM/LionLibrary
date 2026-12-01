package com.singam.lionlibrary.presentation.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.singam.lionlibrary.R

@Composable
internal fun LeadCreditLine(
    names: List<String>,
    isMovie: Boolean,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
) {
    if (names.isEmpty()) return
    Text(
        text =
            stringResource(
                if (isMovie) R.string.details_directed_by else R.string.details_created_by,
                names.joinToString(),
            ),
        modifier = modifier,
        textAlign = TextAlign.Center,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
