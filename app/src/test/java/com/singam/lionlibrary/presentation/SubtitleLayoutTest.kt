package com.singam.lionlibrary.presentation

import assertk.assertThat
import assertk.assertions.isEqualTo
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
    fun `position steps move the bottom gap and stay inside the limits`() {
        assertThat(SubtitleLayout.bottomFraction(0)).isEqualTo(SubtitleLayout.BASE_BOTTOM_FRACTION)
        assertThat(SubtitleLayout.bottomFraction(3)).isEqualTo(0.04f + 3 * 0.02f)
        assertThat(SubtitleLayout.bottomFraction(-2)).isEqualTo(0f)
        assertThat(SubtitleLayout.bottomFraction(-10)).isEqualTo(0f)
        assertThat(SubtitleLayout.bottomFraction(100))
            .isEqualTo(SubtitleLayout.bottomFraction(SubtitleLayout.MAX_POSITION))
    }
}
