package com.singam.lionlibrary.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.singam.lionlibrary.domain.repository.ArtworkRepository
import com.singam.lionlibrary.ui.theme.LionLibraryTheme
import java.io.File

// Dynamic: a publication recomposes only artwork readers, not the whole tree.
val LocalArtworkRevision = compositionLocalOf { 0L }

internal val LocalArtworkStore = staticCompositionLocalOf<ArtworkRepository?> { null }

@Composable
internal fun artworkKey(path: String): String {
    val store = LocalArtworkStore.current
    return remember(path, store, LocalArtworkRevision.current) {
        if (store != null) "$path:${store.versionOf(path)}"
        else {
            // Standalone artwork outside the app's private store has no publication index.
            val file = File(path)
            "$path:${file.lastModified()}:${file.length()}"
        }
    }
}

/** Tries local alternatives after decoding errors; never requires a live image URL. */
@Composable
fun LocalArtwork(
    paths: List<String?>,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center,
    showFallbackWhileLoading: Boolean = false,
    fallback: @Composable () -> Unit = {},
) {
    val candidates = remember(paths) { paths.filterNotNull().distinct() }
    if (candidates.isEmpty()) {
        Box(modifier, contentAlignment = alignment) { fallback() }
        return
    }
    // Only a replacement of one of our candidates should reset the error chain.
    val keys = candidates.map { artworkKey(it) }
    var index by remember(keys) { mutableIntStateOf(0) }
    val path = candidates.getOrNull(index)
    if (path == null) {
        Box(modifier, contentAlignment = alignment) { fallback() }
        return
    }
    val context = LocalContext.current
    val key = keys[index]
    val request =
        remember(context, key) {
            ImageRequest.Builder(context).data(File(path)).memoryCacheKey(key).build()
        }
    // A regular poster needs only a painter. Avoid composing and then removing a fallback
    // icon on every cache hit. Logos still show text while loading and may be transparent.
    if (!showFallbackWhileLoading) {
        AsyncImage(
            model = request,
            contentDescription = contentDescription,
            contentScale = contentScale,
            alignment = alignment,
            modifier = modifier,
            onError = { index++ },
        )
        return
    }
    var loaded by remember(request) { mutableStateOf(false) }
    Box(modifier, contentAlignment = alignment) {
        if (!loaded) fallback()
        AsyncImage(
            model = request,
            contentDescription = contentDescription,
            contentScale = contentScale,
            alignment = alignment,
            modifier = Modifier.fillMaxSize(),
            onSuccess = { loaded = true },
            onError = { index++ },
        )
    }
}

@Composable
fun ArtworkTitle(
    title: String,
    logoPath: String?,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    LocalArtwork(
        listOf(logoPath),
        title,
        modifier,
        ContentScale.Fit,
        showFallbackWhileLoading = true,
    ) {
        Text(
            title,
            style =
                if (compact) MaterialTheme.typography.titleSmall
                else MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            maxLines = if (compact) 1 else 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Preview(name = "Missing artwork")
@Composable
private fun MissingArtworkPreview() {
    LionLibraryTheme {
        Box(Modifier.background(MaterialTheme.colorScheme.background)) {
            ArtworkTitle("Rascal Does Not Dream of a Knapsack Kid", null)
        }
    }
}
