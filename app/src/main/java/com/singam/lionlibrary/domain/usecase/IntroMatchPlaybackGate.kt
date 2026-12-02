package com.singam.lionlibrary.domain.usecase

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Tracks player lifetimes so background decoding can yield while a player is open. */
class IntroMatchPlaybackGate {
    private val players = MutableStateFlow(0)
    val activePlayers = players.asStateFlow()

    fun opened() = players.update { it + 1 }

    fun closed() = players.update { it - 1 }
}
