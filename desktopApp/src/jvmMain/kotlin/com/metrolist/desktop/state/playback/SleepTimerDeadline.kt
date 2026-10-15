package com.metrolist.desktop.state.playback

internal class SleepTimerDeadline(
    durationMs: Long,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val deadlineMs = now() + durationMs

    // Wall-clock changes shift the remaining duration, just like time spent suspended.
    fun remainingMs(): Long = (deadlineMs - now()).coerceAtLeast(0L)
}
