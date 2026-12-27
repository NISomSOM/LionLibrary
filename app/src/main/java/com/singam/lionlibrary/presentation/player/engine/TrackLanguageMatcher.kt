package com.singam.lionlibrary.presentation.player.engine

import com.singam.lionlibrary.domain.model.MediaType

object TrackLanguageMatcher {

    private val ENGLISH_TOKENS = setOf("english", "eng", "en")

    private val JAPANESE_TOKENS = setOf("japanese", "jpn", "jp", "ja")

    // Han characters alone also occur in Chinese labels. Use kana or the language name.
    private val JAPANESE_SCRIPT = Regex("[\\u3040-\\u309F\\u30A0-\\u30FF]|日本語")

    private val SIGNS_TOKENS = setOf("signs", "songs", "s&s")
    private val WORD_SEPARATOR = Regex("[^a-z0-9&]+")

    fun isEnglish(label: String): Boolean = matchesLanguage(label, ENGLISH_TOKENS)

    fun isJapanese(label: String): Boolean {
        if (matchesLanguage(label, JAPANESE_TOKENS)) return true
        return JAPANESE_SCRIPT.containsMatchIn(label)
    }

    fun findBestAudioTrack(tracks: List<EngineTrackInfo>, mediaType: MediaType): EngineTrackInfo? {
        return tracks.firstOrNull { it.fits(mediaType) } ?: tracks.firstOrNull()
    }

    private fun EngineTrackInfo.fits(type: MediaType): Boolean {
        val anime = type == MediaType.ANIME
        val tag = language?.trim()?.lowercase()?.substringBefore('-')?.substringBefore('_')
        return when (tag) {
            null,
            "",
            "und" -> if (anime) isJapanese(label) else isEnglish(label)
            else -> tag in (if (anime) JAPANESE_TOKENS else ENGLISH_TOKENS)
        }
    }

    /**
     * True when the selected audio track already fits [mediaType]'s language, or when no track fits
     * it at all; either way switching would gain nothing and would cut the sound.
     */
    fun keepsSelectedAudio(tracks: List<EngineTrackInfo>, mediaType: MediaType): Boolean {
        val selected = tracks.firstOrNull { it.isSelected } ?: return false
        return selected.fits(mediaType) || tracks.none { it.fits(mediaType) }
    }

    fun findBestSubtitleTrack(tracks: List<EngineTrackInfo>): EngineTrackInfo? {
        if (tracks.isEmpty()) return null
        return tracks.firstOrNull { isEnglish(it.label) && !isSignsOnly(it.label) }
            ?: tracks.firstOrNull { isEnglish(it.label) }
            ?: tracks.firstOrNull { !isSignsOnly(it.label) }
            ?: tracks.first()
    }

    private fun matchesLanguage(label: String, languageTokens: Set<String>): Boolean {
        return label.lowercase().split(WORD_SEPARATOR).any { it in languageTokens }
    }

    private fun isSignsOnly(label: String) = matchesLanguage(label, SIGNS_TOKENS)
}
