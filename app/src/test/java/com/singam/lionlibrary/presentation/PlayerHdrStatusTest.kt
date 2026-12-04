package com.singam.lionlibrary.presentation

import assertk.assertThat
import assertk.assertions.isEqualTo
import com.singam.lionlibrary.presentation.player.PlayerHdrStatus
import org.junit.jupiter.api.Test

class PlayerHdrStatusTest {
    @Test
    fun `shows on or off for HDR files using the display state`() {
        assertThat(PlayerHdrStatus.fromReports(true, true)).isEqualTo(PlayerHdrStatus.ON)
        assertThat(PlayerHdrStatus.fromReports(true, false)).isEqualTo(PlayerHdrStatus.OFF)
    }

    @Test
    fun `SDR files never inherit HDR availability from the display`() {
        for (active in listOf(true, false, null)) {
            assertThat(PlayerHdrStatus.fromReports(false, active))
                .isEqualTo(PlayerHdrStatus.NOT_AVAILABLE)
        }
    }

    @Test
    fun `distinguishes unknown file metadata from unknown display output`() {
        assertThat(PlayerHdrStatus.fromReports(null, true)).isEqualTo(PlayerHdrStatus.UNKNOWN)
        assertThat(PlayerHdrStatus.fromReports(true, null))
            .isEqualTo(PlayerHdrStatus.AVAILABLE_BUT_UNREPORTED)
    }
}
