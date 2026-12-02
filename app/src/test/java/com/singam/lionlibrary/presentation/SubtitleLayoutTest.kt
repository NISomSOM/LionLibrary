package com.singam.lionlibrary.presentation

import assertk.assertThat
import assertk.assertions.isEqualTo
import com.singam.lionlibrary.domain.model.EngineType
import com.singam.lionlibrary.presentation.player.engine.SubtitleLayout
import com.singam.lionlibrary.presentation.player.engine.SubtitleStyle.ANIME
import com.singam.lionlibrary.presentation.player.engine.SubtitleStyle.MOVIES_AND_TV
import org.junit.jupiter.api.Test

class SubtitleLayoutTest {
    // Break vectors: phones changing size, tablets not growing, growth without a cap, an unknown
    // width, and positions moving subtitles below the view or past the limits.

    @Test
    fun `screen based fallback works before the picture is measured`() {
        assertThat(SubtitleLayout.textSizePx(ANIME, 0, 360, 2f)).isEqualTo(38f)
        assertThat(SubtitleLayout.textSizePx(ANIME, 0, 600, 2f)).isEqualTo(57f)
        assertThat(SubtitleLayout.textSizePx(ANIME, 0, 1_200, 1f)).isEqualTo(38f)
        assertThat(SubtitleLayout.textSizePx(ANIME, -1, 0, 1f)).isEqualTo(19f)
        assertThat(SubtitleLayout.textSizePx(MOVIES_AND_TV, 0, 360, 2f)).isEqualTo(44.8f)
    }

    @Test
    fun `measured picture height controls text size through letterboxing and rotation`() {
        assertThat(SubtitleLayout.textSizePx(ANIME, 720, 368, 3.3f)).isEqualTo(36f)
        assertThat(SubtitleLayout.textSizePx(ANIME, 1_216, 368, 3.3f)).isEqualTo(60.8f)
        assertThat(SubtitleLayout.textSizePx(ANIME, 1_216, 600, 2f)).isEqualTo(60.8f)
        assertThat(SubtitleLayout.textSizePx(MOVIES_AND_TV, 1_190, 368, 3.3f)).isEqualTo(70f)
    }

    @Test
    fun `drag positions follow the finger at sub-step distances and respect engine limits`() {
        val height = 500
        assertThat(SubtitleLayout.dragSteps(-5f, height)).isEqualTo(0.5f)
        assertThat(SubtitleLayout.dragSteps(5f, height)).isEqualTo(-0.5f)
        assertThat(SubtitleLayout.translationY(0.5f, height)).isEqualTo(-5f)
        assertThat(SubtitleLayout.constrainPosition(EngineType.EXOPLAYER, -8f)).isEqualTo(-2f)
        assertThat(SubtitleLayout.constrainPosition(EngineType.LIBVLC, -8f)).isEqualTo(-8f)
        assertThat(SubtitleLayout.constrainPosition(EngineType.LIBVLC, 25f)).isEqualTo(15f)
    }

    @Test
    fun `letterboxing adds exactly the available distance below the video`() {
        assertThat(SubtitleLayout.letterboxSteps(500, 100)).isEqualTo(10f)
        assertThat(SubtitleLayout.letterboxSteps(500, -100)).isEqualTo(0f)
        assertThat(SubtitleLayout.letterboxSteps(0, 100)).isEqualTo(0f)
    }
}
