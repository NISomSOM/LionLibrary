package com.singam.lionlibrary.presentation

import assertk.assertThat
import assertk.assertions.isEqualTo
import com.singam.lionlibrary.presentation.navigation.letterboxdPersonSearchUrl
import org.junit.jupiter.api.Test

class LetterboxdPersonLinkTest {
    @Test
    fun `the person's full name is encoded in the cast crew or studios category`() {
        assertThat(letterboxdPersonSearchUrl("Björk A/B + C?"))
            .isEqualTo("https://letterboxd.com/search/cast-crew/Bj%C3%B6rk+A%2FB+%2B+C%3F/")
    }
}
