package com.singam.lionlibrary.presentation

import assertk.assertThat
import assertk.assertions.isEqualTo
import com.singam.lionlibrary.domain.model.EngineType
import com.singam.lionlibrary.presentation.player.engine.SubtitleLayout
import org.junit.jupiter.api.Test

class SubtitleLayoutTest {
    // Break vectors: phones changing size, tablets not growing, growth without a cap, an unknown
    // width, and positions moving subtitles below the view or past the limits.

    @Test
    fun `phones keep 18 sp and tablets grow with the shorter side up to double`() {
        assertThat(SubtitleLayout.baseTextSp(360)).isEqualTo(18f)
        assertThat(SubtitleLayout.baseTextSp(400)).isEqualTo(18f)
        assertThat(SubtitleLayout.baseTextSp(600)).isEqualTo(27f)
        assertThat(SubtitleLayout.baseTextSp(800)).isEqualTo(36f)
        assertThat(SubtitleLayout.baseTextSp(1_200)).isEqualTo(36f)
        assertThat(SubtitleLayout.baseTextSp(0)).isEqualTo(18f)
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
