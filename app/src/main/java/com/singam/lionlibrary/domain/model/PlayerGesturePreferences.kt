package com.singam.lionlibrary.domain.model

enum class PlayerGesture {
    DOUBLE_TAP_SEEK_BACKWARD,
    DOUBLE_TAP_SEEK_FORWARD,
    HOLD_FOR_DOUBLE_SPEED,
    SWIPE_SEEK,
}

enum class DoubleTapSeekDirection {
    BACKWARD,
    FORWARD,
}

data class DoubleTapSeekDuration(val ticks: Int) {
    init {
        require(ticks in 1..12000)
    }

    val seconds
        get() = ticks / 100.0

    companion object {
        val SECONDS_5 = DoubleTapSeekDuration(500)
        val SECONDS_10 = DoubleTapSeekDuration(1000)
        val SECONDS_20 = DoubleTapSeekDuration(2000)
        val SECONDS_30 = DoubleTapSeekDuration(3000)
        val SECONDS_60 = DoubleTapSeekDuration(6000)
        val SECONDS_120 = DoubleTapSeekDuration(12000)

        fun fromStoredSeconds(seconds: Int?, ticks: Int? = null): DoubleTapSeekDuration =
            when {
                ticks != null && ticks in 1..12000 -> DoubleTapSeekDuration(ticks)
                seconds != null && seconds in 1..120 -> DoubleTapSeekDuration(seconds * 100)
                else -> SECONDS_10
            }
    }
}

data class PlayerGesturePreferences(
    val doubleTapSeekBackward: Boolean = true,
    val doubleTapSeekForward: Boolean = true,
    val holdForDoubleSpeed: Boolean = true,
    val swipeSeek: Boolean = true,
    val doubleTapBackwardDuration: DoubleTapSeekDuration = DoubleTapSeekDuration.SECONDS_10,
    val doubleTapForwardDuration: DoubleTapSeekDuration = DoubleTapSeekDuration.SECONDS_10,
)
