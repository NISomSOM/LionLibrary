package com.singam.lionlibrary.presentation.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink

internal fun AnnotatedString.Builder.appendMetadataLink(
    label: String,
    onClick: ((String) -> Unit)?,
) {
    if (onClick == null) {
        append(label)
    } else {
        withLink(
            LinkAnnotation.Clickable(
                tag = label,
                styles = TextLinkStyles(style = SpanStyle(textDecoration = TextDecoration.None)),
                linkInteractionListener = { onClick(label) },
            )
        ) {
            append(label)
        }
    }
}

@Composable
internal fun GenreLinks(
    genres: List<String>,
    onGenreClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (genres.isEmpty()) return
    val text = buildAnnotatedString {
        genres.forEachIndexed { index, genre ->
            if (index > 0) append(" • ")
            appendMetadataLink(genre, onGenreClick)
        }
    }
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        textAlign = TextAlign.Center,
        overflow = TextOverflow.Ellipsis,
    )
}
