package com.singam.lionlibrary.presentation.player.engine

/** Commands remain pending until native playback can honour them. Owned by the main thread. */
internal class PendingPlayback(private val uptimeMs: () -> Long) {
    var playRequested: Boolean = false
        private set

    private var seekMs: Long? = null
    private var lastDispatchMs: Long? = null

    // The first tap is immediate. During a burst, replace the target without extending
    // the deadline each time. Only a seek actually accepted by VLC starts a new window.
    fun seekDelayMs(): Long {
        val previous = lastDispatchMs ?: return 0L
        return (120L - (uptimeMs() - previous)).coerceAtLeast(0L)
    }

    fun play() {
        playRequested = true
    }

    fun pause() {
        playRequested = false
    }

    fun seek(positionMs: Long) {
        seekMs = positionMs.coerceAtLeast(0)
    }

    fun positionWhenSeekable(seekable: Boolean): Long? {
        if (!seekable) return null
        val position = seekMs ?: return null
        seekMs = null
        lastDispatchMs = uptimeMs()
        return position
    }

    fun reset() {
        playRequested = false
        seekMs = null
        lastDispatchMs = null
    }
}
