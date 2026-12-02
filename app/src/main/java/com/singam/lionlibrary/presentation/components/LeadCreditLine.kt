package com.singam.lionlibrary.presentation.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.buildAnnotatedString
import com.singam.lionlibrary.R

@Composable
internal fun LeadCreditLine(
    names: List<String>,
    isMovie: Boolean,
    modifier: Modifier = Modifier,
    onPersonClick: ((String) -> Unit)? = null,
) {
    if (names.isEmpty()) return
    val template =
        stringResource(
            if (isMovie) R.string.details_directed_by else R.string.details_created_by,
            CREDIT_NAMES_PLACEHOLDER,
        )
    val text = buildAnnotatedString {
        append(template.substringBefore(CREDIT_NAMES_PLACEHOLDER))
        names.forEachIndexed { index, name ->
            if (index > 0) append(", ")
            appendMetadataLink(name, onPersonClick)
        }
        append(template.substringAfter(CREDIT_NAMES_PLACEHOLDER, missingDelimiterValue = ""))
    }
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private const val CREDIT_NAMES_PLACEHOLDER = "\uFFFC"
