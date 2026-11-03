package com.metrolist.shared.playback

import com.metrolist.shared.youtube.playback.PlaybackEventKind
import com.metrolist.shared.youtube.playback.PlaybackEventLog
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

object TokenlessStreamRenewal {
    const val RENEW_AFTER_MEDIA_MS = 45_000L
    internal const val RESOLVE_TIMEOUT_MS = 6_000L
    internal const val RETRY_DELAY_MS = 5_000L

    fun needsRenewal(resource: PlaybackResource): Boolean =
        resource.profileId.endsWith("__nopo") && resource.clientName != "local" && !resource.isLive

    suspend fun observe(
        resources: StateFlow<PlaybackResource?>,
        positions: StateFlow<Long>,
        isActive: () -> Boolean,
        renew: suspend (PlaybackResource) -> Boolean,
    ) {
        resources.collectLatest { resource ->
            if (resource == null || !needsRenewal(resource)) return@collectLatest
            var previousPosition = positions.value
            var mediaProgress = 0L
            while (true) {
                positions.first { position ->
                    // Seeking backwards must not extend the lifetime of the current stream session.
                    mediaProgress += (position - previousPosition).coerceAtLeast(0L)
                    previousPosition = position
                    val nearEnd = resource.durationSeconds?.takeIf { it > 0L }?.let { it * 1_000L - position <= 15_000L } == true
                    isActive() && !nearEnd && mediaProgress >= RENEW_AFTER_MEDIA_MS
                }
                if (renew(resource)) {
                    previousPosition = positions.value
                    mediaProgress = 0L
                } else {
                    delay(RETRY_DELAY_MS)
                }
            }
        }
    }

    suspend fun renew(
        current: PlaybackResource,
        positionMs: () -> Long,
        isCurrent: () -> Boolean,
        resolve: suspend (String?, Set<String>) -> PlaybackResource,
        replace: suspend (PlaybackResource) -> Boolean,
    ): Boolean {
        // A manual override must not prevent trying another client before renewing the current one.
        val attempts = listOf(null, current.profileId.removeSuffix("__nopo"))
        for (override in attempts) {
            if (!isCurrent()) return false
            PlaybackEventLog.info(
                PlaybackEventKind.RECOVERY,
                "Proactive tokenless stream re-resolution started.",
                videoId = current.videoId,
                clientName = current.clientName,
                profileId = current.profileId,
                details = mapOf("positionMs" to positionMs().toString(), "selection" to (override ?: "automatic")),
            )
            try {
                val fresh =
                    withTimeoutOrNull(RESOLVE_TIMEOUT_MS) {
                        resolve(override, if (override == null) setOf(current.profileId) else emptySet())
                    }
                if (!isCurrent()) return false
                if (fresh != null) {
                    PlaybackEventLog.info(
                        PlaybackEventKind.RECOVERY,
                        "Proactive stream renewal resolved a replacement.",
                        videoId = fresh.videoId,
                        clientName = fresh.clientName,
                        profileId = fresh.profileId,
                        details = mapOf("positionMs" to positionMs().toString(), "previousProfile" to current.profileId),
                    )
                }
                if (fresh != null && replace(fresh)) {
                    PlaybackEventLog.info(
                        PlaybackEventKind.RECOVERY,
                        "Proactive stream renewal committed at the current position.",
                        videoId = fresh.videoId,
                        clientName = fresh.clientName,
                        profileId = fresh.profileId,
                        details = mapOf("positionMs" to positionMs().toString(), "previousProfile" to current.profileId),
                    )
                    return true
                }
                PlaybackEventLog.warn(
                    PlaybackEventKind.RECOVERY,
                    "Proactive stream renewal did not prepare a replacement; retaining current playback.",
                    videoId = current.videoId,
                    clientName = fresh?.clientName ?: current.clientName,
                    profileId = fresh?.profileId ?: current.profileId,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                PlaybackEventLog.warn(
                    PlaybackEventKind.RECOVERY,
                    "Proactive stream renewal failed; retaining current playback.",
                    videoId = current.videoId,
                    clientName = current.clientName,
                    profileId = current.profileId,
                    error = error,
                )
            }
        }
        return false
    }
}
