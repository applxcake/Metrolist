package com.metrolist.android.playback

import androidx.media3.common.Player

internal fun shouldMonitorPlaybackProgress(
    playWhenReady: Boolean,
    suppressionReason: Int,
    playbackState: Int,
    transitionPending: Boolean,
    offloadRequested: Boolean,
): Boolean =
    playWhenReady && suppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE && !transitionPending &&
        // PCM buffering uses source timeouts; ready output must advance even when offload is disabled.
        (playbackState == Player.STATE_READY || (offloadRequested && playbackState == Player.STATE_BUFFERING))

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
