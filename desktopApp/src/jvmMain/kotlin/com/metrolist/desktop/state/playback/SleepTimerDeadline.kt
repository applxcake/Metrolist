package com.metrolist.desktop.state.playback

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

internal fun endOfSongSleepTimerProgress(
    position: Flow<Long>,
    duration: Flow<Long>,
    speed: Flow<Float>,
): Flow<Pair<Long?, Float>> =
    combine(position, duration, speed) { positionMs, durationMs, playbackSpeed ->
        val remaining = durationMs.takeIf { it > 0L }?.let { desktopRemainingOutputMs(positionMs, it, playbackSpeed) }
        remaining to (remaining?.let { (it / 60_000f).coerceIn(0f, 1f) } ?: 1f)
    }

internal class SleepTimerDeadline(
    durationMs: Long,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val deadlineMs = now() + durationMs

    // Wall-clock changes shift the remaining duration, just like time spent suspended.
    fun remainingMs(): Long = (deadlineMs - now()).coerceAtLeast(0L)
}
