package com.metrolist.android.playback

internal fun playbackPollIntervalMs(
    fineProgressActive: Boolean,
    positionMs: Long,
    durationMs: Long,
    playbackSpeed: Float,
    crossfadeEnabled: Boolean,
    crossfadeDurationMs: Long,
): Long {
    if (fineProgressActive) return 100L
    if (!crossfadeEnabled || durationMs <= 0L) return 1_000L
    // Enter fine polling before one background tick could cross the transition boundary.
    val untilCrossfadeMs = durationMs - positionMs - crossfadeDurationMs
    return if (untilCrossfadeMs <= 1_100L * playbackSpeed.coerceAtLeast(1f)) 100L else 1_000L
}
