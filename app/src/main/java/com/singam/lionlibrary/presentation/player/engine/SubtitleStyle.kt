package com.singam.lionlibrary.presentation.player.engine

import androidx.annotation.FontRes
import com.singam.lionlibrary.R

enum class SubtitleStyle(
    @param:FontRes @get:FontRes internal val fontResource: Int,
    internal val nativeFontFamily: String,
    internal val pictureHeightDivisor: Int,
    internal val outlinePercent: Int,
    internal val shadowOpacity: Int,
) {
    MOVIES_AND_TV(R.font.roboto_subtitle_bold, "Roboto", 17, 4, 0),
    ANIME(R.font.arimo_bold, "Arimo", 20, 11, 128),
}
