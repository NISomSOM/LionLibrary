package com.singam.lionlibrary.presentation.player.engine

import android.graphics.Paint
import android.text.SpannableString
import android.text.Spanned
import android.text.TextPaint
import android.text.style.CharacterStyle
import android.text.style.TypefaceSpan
import androidx.annotation.OptIn
import androidx.media3.common.text.Cue
import androidx.media3.common.util.UnstableApi

@OptIn(UnstableApi::class)
internal fun Cue.withDefaultStyle(outline: CharacterStyle): Cue {
    val text = text?.takeIf { it.isNotEmpty() } ?: return this
    val styledText = SpannableString(text)
    // Keep emphasis spans and cue geometry while applying the dialogue face consistently.
    for (span in styledText.getSpans(0, text.length, TypefaceSpan::class.java)) {
        styledText.removeSpan(span)
    }
    styledText.setSpan(outline, 0, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    return buildUpon().setText(styledText).build()
}

internal class SubtitleOutline(private val style: SubtitleStyle) : CharacterStyle() {
    override fun updateDrawState(paint: TextPaint) {
        // Media3 paints the outline before the white fill. The stroke extends half its width
        // outside the glyph, so double the desired thickness.
        if (paint.style != Paint.Style.FILL_AND_STROKE) return
        val size = paint.textSize
        paint.strokeWidth = size * style.outlinePercent * 0.02f
        if (style.shadowOpacity > 0) {
            val shadowColor = style.shadowOpacity shl 24
            paint.setShadowLayer(size * 0.015f, size * 0.04f, size * 0.06f, shadowColor)
        }
    }
}
