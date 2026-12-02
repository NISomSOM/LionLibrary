package com.singam.lionlibrary.data.storage

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.net.toUri
import com.singam.lionlibrary.domain.model.FolderGrantPolicy
import com.singam.lionlibrary.domain.model.FolderTree
import com.singam.lionlibrary.domain.repository.FolderAccessRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SafFolderAccessRepository(private val context: Context) : FolderAccessRepository {
    override suspend fun releaseIfUnused(previousUri: String, inUse: List<String>) =
        withContext(Dispatchers.IO) {
            if (previousUri.isBlank()) return@withContext
            val previous = previousUri.toUri()
            // Unparseable identity: keep the grant rather than guess.
            val previousTree = previous.tree() ?: return@withContext
            val inUseTrees = inUse.filter { it.isNotBlank() }.map { it.toUri().tree() }
            if (inUse.any { it.isNotBlank() } && inUseTrees.any { it == null }) return@withContext
            if (!FolderGrantPolicy.canRelease(previousTree, inUseTrees)) return@withContext
            val resolver = context.contentResolver
            val held =
                resolver.persistedUriPermissions.firstOrNull { it.uri == previous }
                    ?: return@withContext
            val read = Intent.FLAG_GRANT_READ_URI_PERMISSION.takeIf { held.isReadPermission } ?: 0
            val write =
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION.takeIf { held.isWritePermission } ?: 0
            try {
                resolver.releasePersistableUriPermission(previous, read or write)
            } catch (_: SecurityException) {
                // Already gone or never persisted: nothing to release.
            }
        }

    private fun Uri.tree(): FolderTree? =
        try {
            authority?.let { FolderTree(it, DocumentsContract.getTreeDocumentId(this)) }
        } catch (_: IllegalArgumentException) {
            null
        }
}
