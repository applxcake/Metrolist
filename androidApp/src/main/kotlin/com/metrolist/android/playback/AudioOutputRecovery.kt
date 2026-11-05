package com.metrolist.android.playback

private const val OUTPUT_RECOVERY_BACKOFF_MS = 60_000L
private const val PCM_OUTPUT_STALL_MS = 4_000L

internal data class AudioOutputSignal(
    val routeId: Int?,
    val bluetooth: Boolean,
    val stalled: Boolean = false,
    val initialRoute: Boolean = false,
)

internal data class AudioOutputRecoveryState(
    val routeId: Int? = null,
    val bluetooth: Boolean = false,
    val pending: Boolean = false,
    val attempted: Boolean = false,
    val lastAttemptMs: Long? = null,
)

internal data class AudioOutputRecoveryDecision(
    val state: AudioOutputRecoveryState,
    val rebuild: Boolean,
)

internal fun decideAudioOutputRecovery(
    state: AudioOutputRecoveryState,
    signal: AudioOutputSignal?,
    eligible: Boolean,
    nowMs: Long,
): AudioOutputRecoveryDecision {
    // Null routes occur while paused. A replacement's first route must not rearm recovery.
    val routeChanged =
        signal?.routeId != null && !signal.initialRoute && state.routeId != null && signal.routeId != state.routeId
    val routed =
        if (signal?.routeId == null) {
            state
        } else {
            state.copy(
                routeId = signal.routeId,
                bluetooth = signal.bluetooth,
                pending = if (routeChanged) signal.bluetooth else state.pending,
                attempted = if (routeChanged) false else state.attempted,
            )
        }
    val rebuild =
        routed.bluetooth && (routed.pending || (signal?.stalled == true && signal.bluetooth)) && !routed.attempted && eligible &&
            (routed.lastAttemptMs == null || nowMs - routed.lastAttemptMs >= OUTPUT_RECOVERY_BACKOFF_MS)
    return AudioOutputRecoveryDecision(
        routed.copy(
            pending = routed.pending && !rebuild,
            attempted = routed.attempted || rebuild,
            lastAttemptMs = if (rebuild) nowMs else routed.lastAttemptMs,
        ),
        rebuild,
    )
}

internal class PcmOutputStallProbe {
    private var previousFrame: Long? = null
    private var unchangedSinceMs = 0L

    fun reset() {
        previousFrame = null
    }

    fun observe(
        nowMs: Long,
        timestampFrame: Long?,
        writtenFrames: Long,
        expectProgress: Boolean,
    ): Boolean {
        if (!expectProgress || timestampFrame == null || writtenFrames <= timestampFrame) {
            reset()
            return false
        }
        if (previousFrame != timestampFrame) unchangedSinceMs = nowMs
        previousFrame = timestampFrame
        return nowMs - unchangedSinceMs >= PCM_OUTPUT_STALL_MS
    }
}
