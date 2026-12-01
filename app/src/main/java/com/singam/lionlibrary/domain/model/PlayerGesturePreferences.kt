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

enum class DoubleTapSeekDuration(val seconds: Int) {
    SECONDS_5(5),
    SECONDS_10(10),
    SECONDS_20(20),
    SECONDS_30(30),
    SECONDS_60(60),
    SECONDS_120(120);

    companion object {
        fun fromStoredSeconds(seconds: Int?): DoubleTapSeekDuration =
            entries.firstOrNull { it.seconds == seconds } ?: SECONDS_10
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
