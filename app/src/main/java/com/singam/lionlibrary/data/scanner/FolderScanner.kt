package com.singam.lionlibrary.data.scanner

import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class FolderPermissionException(message: String) : Exception(message)

/**
 * Walks the Movies and Shows roots. Listing is [SafFolderLister]'s job and the folder rules live in
 * [FolderClassifier]; this class only connects them. A folder that cannot be listed throws
 * [FolderPermissionException] or [FolderUnavailableException] instead of scanning as empty.
 */
class FolderScanner(private val lister: SafFolderLister, parser: FileNameParser) {
    private val classifier = FolderClassifier(parser, lister)

    // excludedTreeUri: the Shows folder, skipped if it lives inside the Movies folder.
    suspend fun scanMoviesFolder(
        treeUri: Uri,
        excludedTreeUri: Uri? = null,
    ): List<ScannedCandidate<Uri>> =
        withContext(Dispatchers.IO) {
            val excludeKey = excludedTreeUri?.let { uri ->
                runCatching { "${uri.authority}:${DocumentsContract.getTreeDocumentId(uri)}" }
                    .getOrNull()
            }
            classifier.scanMovies(lister.root(treeUri), excludeKey)
        }

    suspend fun scanShowsFolder(treeUri: Uri): List<ScannedCandidate<Uri>> =
        withContext(Dispatchers.IO) {
            classifier.scanShows(lister.root(treeUri))
        }
}
