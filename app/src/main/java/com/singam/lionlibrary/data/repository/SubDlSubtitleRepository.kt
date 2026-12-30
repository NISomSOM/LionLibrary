package com.singam.lionlibrary.data.repository

import android.content.Context
import android.util.AtomicFile
import com.singam.lionlibrary.data.remote.SubDlClient
import com.singam.lionlibrary.data.storage.SubtitleSidecars
import com.singam.lionlibrary.domain.model.PlaybackTarget
import com.singam.lionlibrary.domain.repository.OnlineSubtitle
import com.singam.lionlibrary.domain.repository.OnlineSubtitleRepository
import com.singam.lionlibrary.domain.repository.SubtitleError
import com.singam.lionlibrary.domain.repository.SubtitleException
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal class SubDlSubtitleRepository(
    context: Context,
    private val client: SubDlClient,
    private val sidecars: SubtitleSidecars,
) : OnlineSubtitleRepository {
    private val keyFile = AtomicFile(File(context.noBackupFilesDir, "subdl_api_key"))
    private val keyLock = Mutex()
    private val keyRevision = MutableStateFlow(0L)
    override val apiKeyConfigured = keyRevision.map { hasApiKey() }.distinctUntilChanged()

    override suspend fun hasApiKey(): Boolean = apiKey().isNotBlank()

    override suspend fun setApiKey(value: String) {
        keyAccess {
            try {
                if (value.isBlank()) keyFile.delete()
                else {
                    val output = keyFile.startWrite()
                    try {
                        output.write(value.trim().toByteArray())
                        keyFile.finishWrite(output)
                    } catch (error: IOException) {
                        keyFile.failWrite(output)
                        throw error
                    }
                }
            } catch (_: IOException) {
                throw SubtitleException(SubtitleError.STORAGE)
            }
            keyRevision.update { it + 1 }
        }
    }

    override suspend fun search(target: PlaybackTarget, query: String, language: String) =
        client.search(
            apiKey().ifBlank { throw SubtitleException(SubtitleError.API_KEY) },
            target,
            query,
            language,
        )

    override suspend fun saved(target: PlaybackTarget) = sidecars.saved(target)

    override suspend fun folderRequiringWriteAccess(target: PlaybackTarget) =
        sidecars.folderRequiringWriteAccess(target)

    override suspend fun grantWriteAccess(target: PlaybackTarget, chosenTree: String) =
        sidecars.grantWriteAccess(target, chosenTree)

    override suspend fun download(target: PlaybackTarget, result: OnlineSubtitle) =
        sidecars.save(target, result, client.download(result, apiKey()))

    private suspend fun apiKey(): String = keyAccess {
        try {
            keyFile.readFully().decodeToString()
        } catch (_: FileNotFoundException) {
            ""
        } catch (_: IOException) {
            throw SubtitleException(SubtitleError.STORAGE)
        }
    }

    private suspend fun <T> keyAccess(block: () -> T): T =
        withContext(Dispatchers.IO) { keyLock.withLock { block() } }
}
