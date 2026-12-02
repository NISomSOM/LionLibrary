package com.singam.lionlibrary.presentation.player.engine

import android.content.Context
import com.singam.lionlibrary.domain.model.EngineType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface PlayerEngineFactory {
    suspend fun create(
        type: EngineType,
        subtitleStyle: SubtitleStyle = SubtitleStyle.MOVIES_AND_TV,
    ): LionPlayerEngine
}

class AndroidPlayerEngineFactory(private val context: Context) : PlayerEngineFactory {
    override suspend fun create(type: EngineType, subtitleStyle: SubtitleStyle) =
        when (type) {
            EngineType.EXOPLAYER -> ExoPlayerEngine(context, subtitleStyle)
            EngineType.LIBVLC ->
                withContext(Dispatchers.IO) { LibVlcPlayerEngine(context, subtitleStyle) }
        }
}
