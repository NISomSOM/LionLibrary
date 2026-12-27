package com.singam.lionlibrary.data.storage

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract as DC
import android.util.Log
import androidx.core.net.toUri
import com.singam.lionlibrary.data.remote.SubtitlePayload
import com.singam.lionlibrary.data.remote.subtitleExtension
import com.singam.lionlibrary.data.remote.subtitleExtensions
import com.singam.lionlibrary.domain.model.PlaybackTarget
import com.singam.lionlibrary.domain.model.StorageNode
import com.singam.lionlibrary.domain.repository.LocalSubtitle
import com.singam.lionlibrary.domain.repository.OnlineSubtitle
import com.singam.lionlibrary.domain.repository.SubtitleError
import com.singam.lionlibrary.domain.repository.SubtitleException
import com.singam.lionlibrary.domain.repository.SubtitleWriteFolder
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal class SubtitleSidecars(
    context: Context,
    private val documents: SafLibraryDocuments,
    private val gate: LibraryMutationGate,
) {
    private val resolver = context.applicationContext.contentResolver

    suspend fun folderRequiringWriteAccess(target: PlaybackTarget): SubtitleWriteFolder? = storage {
        val tree = tree(target)
        if (resolver.persistedUriPermissions.any { it.uri == tree && it.isWritePermission })
            return@storage null
        val id = DC.getTreeDocumentId(tree)
        val name =
            displayName(DC.buildDocumentUriUsingTree(tree, id))
                ?: throw IOException("Library folder is unavailable")
        SubtitleWriteFolder(tree.toString(), name)
    }

    suspend fun grantWriteAccess(target: PlaybackTarget, chosenTree: String) = storage {
        val expected = tree(target)
        if (chosenTree.toUri() != expected) throw SubtitleException(SubtitleError.FOLDER_SELECTION)
        resolver.takePersistableUriPermission(expected, Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
    }

    suspend fun saved(target: PlaybackTarget): List<LocalSubtitle> = storage {
        val siblings = siblings(target)
        val stem = siblings.video.name.substringBeforeLast('.')
        val prefix = subtitlePrefix(siblings.video)
        val currentId = target.subtitlePath?.let(documents::location)?.id
        siblings.children
            .filter {
                !it.directory &&
                    subtitleExtension(it.name) in subtitleExtensions &&
                    (it.id == currentId ||
                        it.name.startsWith(prefix) ||
                        belongsToVideo(stem, it.name, siblings.children))
            }
            .map { localSubtitle(siblings.uri(it.id), it.name, prefix) }
            .sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    suspend fun save(
        target: PlaybackTarget,
        result: OnlineSubtitle,
        payload: SubtitlePayload,
    ): LocalSubtitle =
        gate.mutex.withLock {
            storage {
                val siblings = siblings(target)
                val id = shortHash(result.path)
                val prefix = subtitlePrefix(siblings.video)
                // Source id, plus display metadata, keeps releases selectable and repeated
                // downloads idempotent.
                val name =
                    "$prefix$id.${safeName(result.language, 12)}.${safeName(result.release, 64)}.${payload.extension}"
                val existing =
                    siblings.children.firstOrNull {
                        !it.directory && it.size > 0 && it.name.startsWith("$prefix$id.")
                    }
                if (existing != null)
                    return@storage localSubtitle(siblings.uri(existing.id), existing.name, prefix)

                var created: Uri? = null
                var written = false
                try {
                    val creating =
                        DC.createDocument(
                            resolver,
                            siblings.folder,
                            "application/octet-stream",
                            name,
                        ) ?: throw IOException("Folder cannot be written")
                    created = creating
                    val uri = siblings.uri(DC.getDocumentId(creating))
                    resolver.openOutputStream(uri, "w")?.use { it.write(payload.bytes) }
                        ?: throw IOException("Subtitle could not be written")
                    currentCoroutineContext().ensureActive()
                    written = true
                    val actualName = displayName(uri) ?: name
                    localSubtitle(uri, actualName, prefix)
                } finally {
                    if (!written && created != null) {
                        // Keep the original write failure even when the provider refuses cleanup.
                        val deleted =
                            try {
                                DC.deleteDocument(resolver, created)
                            } catch (_: Exception) {
                                false
                            }
                        if (!deleted)
                            Log.w("SubtitleSidecars", "Could not remove incomplete subtitle")
                    }
                }
            }
        }

    private suspend fun siblings(target: PlaybackTarget) =
        documents.siblings(target.filePath ?: throw IOException("No video"))

    private fun tree(target: PlaybackTarget): Uri {
        val file = target.filePath?.let(documents::location) ?: throw IOException("No video tree")
        return DC.buildTreeDocumentUri(file.authority, file.treeId)
    }

    private fun displayName(uri: Uri): String? =
        resolver.query(uri, arrayOf(DC.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use {
            cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }

    private suspend fun <T> storage(block: suspend () -> T): T =
        withContext(Dispatchers.IO) {
            try {
                block()
            } catch (_: IOException) {
                throw SubtitleException(SubtitleError.STORAGE)
            } catch (_: SecurityException) {
                throw SubtitleException(SubtitleError.STORAGE)
            } catch (_: IllegalArgumentException) {
                throw SubtitleException(SubtitleError.STORAGE)
            } catch (_: UnsupportedOperationException) {
                throw SubtitleException(SubtitleError.STORAGE)
            }
        }

    private fun DocumentSiblings.uri(id: String) = DC.buildDocumentUriUsingTree(tree, id)

    private fun localSubtitle(uri: Uri, name: String, prefix: String): LocalSubtitle {
        val label =
            name
                .takeIf { it.startsWith(prefix) }
                ?.removePrefix(prefix)
                ?.substringAfter('.', "")
                ?.substringAfter('.', "")
                ?.substringBeforeLast('.')
                ?.takeIf { it.isNotBlank() } ?: name
        return LocalSubtitle(uri.toString(), name, label)
    }

    private fun subtitlePrefix(video: StorageNode): String {
        val stem = video.name.substringBeforeLast('.')
        return "${safeName(stem, 64)}.subdl-${shortHash(video.id)}."
    }

    private fun belongsToVideo(stem: String, name: String, children: List<StorageNode>): Boolean {
        val sidecarStem = name.substringBeforeLast('.')
        fun matches(candidate: String) =
            sidecarStem.equals(candidate, ignoreCase = true) ||
                sidecarStem.startsWith("$candidate.", ignoreCase = true)
        return matches(stem) &&
            children.none {
                val other = it.name.substringBeforeLast('.')
                it.video && other.length > stem.length && matches(other)
            }
    }

    private fun safeName(value: String, maxLength: Int): String =
        value.replace(Regex("[^A-Za-z0-9._-]+"), "-").trim('.', '-', '_').take(maxLength).ifBlank {
            "subtitle"
        }

    private fun shortHash(value: String): String =
        MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).take(8).joinToString("") {
            "%02x".format(Locale.ROOT, it)
        }
}
