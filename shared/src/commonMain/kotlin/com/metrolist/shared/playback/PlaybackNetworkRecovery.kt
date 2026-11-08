package com.metrolist.shared.playback

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.TimeSource

object PlaybackNetworkRecovery {
    fun handles(category: PlaybackFailureCategory): Boolean =
        category == PlaybackFailureCategory.NETWORK || category == PlaybackFailureCategory.TIMEOUT

    fun handles(
        failure: PlaybackFailure,
        preparationCategory: PlaybackFailureCategory,
    ): Boolean =
        // A candidate's preparation error does not make the original stream's timeout terminal.
        failure.isMediaSourceFailure && (handles(failure.category) || handles(preparationCategory))

    /** Keep the outgoing buffer alive; only time spent wanting stalled playback consumes the wait. */
    suspend fun recover(
        isCurrent: () -> Boolean,
        connected: () -> Boolean,
        wantsPlayback: () -> Boolean,
        positionMs: () -> Long,
        onReconnecting: (Boolean) -> Unit,
        timeSource: TimeSource = TimeSource.Monotonic,
        retry: suspend () -> Boolean,
    ): Boolean =
        coroutineScope {
            val clock = timeSource.markNow()
            var previousTime = 0L
            var previousPosition = positionMs()
            var stalledMs = 0L
            var nextAttemptMs = 0L
            var backoffMs = 1_000L
            var attempt: Deferred<Boolean>? = null
            var recovered = false
            try {
                while (true) {
                    val now = clock.elapsedNow().inWholeMilliseconds
                    if (attempt?.isCompleted == true) {
                        if (attempt.await()) {
                            recovered = true
                            break
                        }
                        attempt = null
                        nextAttemptMs = now + backoffMs
                        backoffMs = (backoffMs * 2).coerceAtMost(10_000L)
                    }
                    if (!isCurrent()) break
                    val position = positionMs()
                    stalledMs = if (!wantsPlayback() || position != previousPosition) 0L else stalledMs + (now - previousTime)
                    previousTime = now
                    previousPosition = position
                    onReconnecting(stalledMs >= 1_000L)
                    if (stalledMs >= 120_000L) break
                    if (attempt == null && connected() && now >= nextAttemptMs) {
                        attempt =
                            async {
                                try {
                                    withTimeoutOrNull(30_000L) { retry() } == true
                                } catch (cancelled: CancellationException) {
                                    // A resolver flight can be invalidated by another route update without cancelling this recovery.
                                    currentCoroutineContext().ensureActive()
                                    false
                                }
                            }
                    }
                    delay(250L)
                }
                recovered
            } finally {
                attempt?.cancel()
                onReconnecting(false)
            }
        }
}
