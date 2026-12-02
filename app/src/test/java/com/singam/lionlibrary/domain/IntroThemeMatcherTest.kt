package com.singam.lionlibrary.domain

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import com.singam.lionlibrary.domain.usecase.IntroThemeMatcher
import com.singam.lionlibrary.domain.usecase.IntroThemeMatcher.Range
import kotlin.random.Random
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class IntroThemeMatcherTest {
    private val rate = IntroThemeMatcher.SAMPLE_RATE
    private val opening = audio(12, 100)

    @Test
    fun `learns boundaries from three episodes and finds a fourth with a different cold open`() {
        val theme =
            IntroThemeMatcher.learn(
                episode(8, 1),
                Range(9 * rate, 21 * rate),
                listOf(episode(14, 2), episode(5, 3)),
            )

        assertThat(theme).isNotNull()
        assertThat(theme?.let { IntroThemeMatcher.find(it, episode(17, 4)) })
            .isEqualTo(Range(17 * rate, 29 * rate))
    }

    @Test
    fun `refuses a shortened opening and a repeated opening`() {
        val theme = checkNotNull(IntroThemeMatcher.template(opening, Range(0, opening.size)))
        val shortened = opening.copyOf(9 * rate) + audio(4, 2)
        val repeated = opening + audio(4, 3) + opening

        assertThat(IntroThemeMatcher.find(theme, shortened)).isNull()
        assertThat(IntroThemeMatcher.find(theme, repeated)).isNull()
    }

    @Test
    fun `can learn a unique repeated opening without a provider hint`() = runTest {
        val theme = IntroThemeMatcher.discover(listOf(episode(4, 1), episode(8, 2), episode(6, 3)))

        assertThat(theme).isNotNull()
        assertThat(theme?.let { IntroThemeMatcher.find(it, episode(10, 4)) })
            .isEqualTo(Range(10 * rate, 22 * rate))
    }

    private fun episode(coldOpenSeconds: Int, seed: Int) =
        audio(coldOpenSeconds, seed) + opening + audio(6, -seed)

    private fun audio(seconds: Int, seed: Int): ShortArray {
        val random = Random(seed)
        return ShortArray(seconds * rate) { random.nextInt(-9_000, 9_000).toShort() }
    }
}
