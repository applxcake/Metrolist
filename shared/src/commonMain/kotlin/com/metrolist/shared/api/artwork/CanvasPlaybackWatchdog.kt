package com.metrolist.shared.api.artwork

/** Stops a stalled cover even when the decoder never reports an error. */
class CanvasPlaybackWatchdog {
    private var lastFrame = 0L
    private var waitingSinceMs: Long? = null

    fun reset() {
        waitingSinceMs = null
    }

    fun isStalled(
        nowMs: Long,
        renderedFrames: Long,
        expectingFrames: Boolean,
    ): Boolean {
        if (!expectingFrames || renderedFrames != lastFrame) {
            lastFrame = renderedFrames
            waitingSinceMs = if (expectingFrames) nowMs else null
            return false
        }
        val since = waitingSinceMs ?: nowMs.also { waitingSinceMs = it }
        return nowMs - since >= 15_000L
    }
}
