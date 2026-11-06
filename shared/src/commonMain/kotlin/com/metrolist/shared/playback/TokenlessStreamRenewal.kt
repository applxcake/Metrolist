package com.metrolist.shared.playback

import com.metrolist.innertubex.extraction.strategy.PlaybackClientCatalog
import com.metrolist.shared.youtube.playback.PlaybackEventKind
import com.metrolist.shared.youtube.playback.PlaybackEventLog
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withTimeoutOrNull

object TokenlessStreamRenewal {
    const val RENEW_AFTER_MEDIA_MS = 45_000L
    internal const val BACKGROUND_RENEW_AFTER_MEDIA_MS = 20_000L
    internal const val RESOLVE_TIMEOUT_MS = 6_000L
    internal const val SAMSUNG_RESOLVE_TIMEOUT_MS = 40_000L
    internal const val SAMSUNG_CLIENT_ID = "TVHTML5_SAMSUNG"
    internal const val SAMSUNG_PROFILE_ID = "${SAMSUNG_CLIENT_ID}__nopo"
    internal const val RETRY_DELAY_MS = 5_000L
    internal const val MAX_ATTEMPTS = 3

    fun needsRenewal(resource: PlaybackResource): Boolean =
        resource.profileId.endsWith("__nopo") && resource.profileId != SAMSUNG_PROFILE_ID &&
            resource.clientName != "local" && !resource.isLive

    private val tokenlessProfiles = PlaybackClientCatalog.manifests.map { "${it.id}__nopo" }.toSet()

    fun recoveryExclusions(
        resource: PlaybackResource?,
        positionMs: Long,
    ): Set<String> =
        if (resource != null && needsRenewal(resource) && positionMs >= RENEW_AFTER_MEDIA_MS) {
            tokenlessProfiles + resource.profileId
        } else {
            emptySet()
        }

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
            repeat(MAX_ATTEMPTS) { attempt ->
                positions.first { position ->
                    // Seeking backwards must not extend the lifetime of the current stream session.
                    mediaProgress += (position - previousPosition).coerceAtLeast(0L)
                    previousPosition = position
                    val nearEnd = resource.durationSeconds?.takeIf { it > 0L }?.let { it * 1_000L - position <= 15_000L } == true
                    // Leave time for the token attempt, Samsung's pre-roll wait and replacement preparation.
                    isActive() && !nearEnd &&
                        (mediaProgress >= BACKGROUND_RENEW_AFTER_MEDIA_MS || position >= BACKGROUND_RENEW_AFTER_MEDIA_MS)
                }
                if (renew(resource)) return@collectLatest
                if (attempt < MAX_ATTEMPTS - 1) delay(RETRY_DELAY_MS)
            }
        }
    }

    suspend fun resolveForPreload(
        resource: PlaybackResource,
        resolve: suspend (String, Set<String>) -> PlaybackResource,
    ): PlaybackResource {
        // A late token can carry this stream; Samsung is for streams with no token path.
        if (!needsRenewal(resource) || resource.sabrTokenSupplier != null) return resource
        return resolveSamsung(resource, resolve) ?: resource
    }

    private suspend fun resolveSamsung(
        current: PlaybackResource,
        resolve: suspend (String, Set<String>) -> PlaybackResource,
    ): PlaybackResource? =
        try {
            withTimeoutOrNull(SAMSUNG_RESOLVE_TIMEOUT_MS) {
                resolve(SAMSUNG_CLIENT_ID, tokenlessProfiles - SAMSUNG_PROFILE_ID + current.profileId)
            }?.takeIf { it.videoId == current.videoId && it.profileId == SAMSUNG_PROFILE_ID }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }

    suspend fun renew(
        current: PlaybackResource,
        positionMs: () -> Long,
        isCurrent: () -> Boolean,
        resolve: suspend (String?, Set<String>) -> PlaybackResource,
        replace: suspend (PlaybackResource) -> Boolean,
    ): Boolean {
        // A fresh tokenless URL may have the same absolute cutoff.
        val excluded = tokenlessProfiles + current.profileId
        if (!needsRenewal(current) || !isCurrent()) return false
        PlaybackEventLog.info(
            PlaybackEventKind.RECOVERY,
            "Proactive tokenless stream re-resolution started.",
            videoId = current.videoId,
            clientName = current.clientName,
            profileId = current.profileId,
            details = mapOf("positionMs" to positionMs().toString(), "selection" to "automatic"),
        )
        try {
            val fresh =
                supervisorScope {
                    val pending =
                        async {
                            val tokenResource =
                                try {
                                    withTimeoutOrNull(RESOLVE_TIMEOUT_MS) { resolve(null, excluded) }
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (_: Exception) {
                                    null
                                }
                            tokenResource?.takeIf { it.videoId == current.videoId && !needsRenewal(it) }
                                ?: if (isCurrent()) {
                                    resolveSamsung(
                                        current,
                                    ) { override, exclusions -> resolve(override, exclusions) }
                                } else {
                                    null
                                }
                        }
                    val cancellation =
                        launch {
                            while (isCurrent()) delay(100L)
                            pending.cancel()
                        }
                    try {
                        pending.await()
                    } catch (cancelled: CancellationException) {
                        currentCoroutineContext().ensureActive()
                        if (isCurrent()) throw cancelled
                        null
                    } finally {
                        cancellation.cancel()
                    }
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
            if (fresh != null && !needsRenewal(fresh) && replace(fresh)) {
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
        return false
    }
}
