package com.metrolist.shared.youtube.playback

import com.metrolist.shared.youtube.extraction.InnerTubeExtractor
import com.metrolist.shared.youtube.extraction.models.ContentHints
import com.metrolist.shared.youtube.logging.YtLogger
import kotlinx.coroutines.CancellationException
import kotlin.time.Clock

class DefaultStreamResolver(
    private val extractor: InnerTubeExtractor,
    private val tokenProvider: TokenProvider,
) : StreamResolver {
    companion object {
        private const val TAG = "StreamResolver"
        private const val FAILED_PROFILE_TTL_MS = 120_000L
        private const val FALLBACK_RESOURCE_TTL_MS = 120_000L
        private const val CACHE_EXPIRY_SAFETY_WINDOW_MS = 10_000L
    }

    private val failedProfilesByVideo = mutableMapOf<String, MutableMap<String, Long>>()
    private val resourceCacheByVideo = mutableMapOf<String, CachedPlaybackResource>()

    private data class CachedPlaybackResource(
        val resource: PlaybackResource,
        val expiresAtMs: Long,
        val isExplicit: Boolean?,
    )

    override suspend fun prewarm() {
        val startTime = Clock.System.now().toEpochMilliseconds()
        try {
            extractor.prewarm()
            YtLogger.d(TAG, "prewarm done elapsed=${Clock.System.now().toEpochMilliseconds() - startTime}ms")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            YtLogger.d(TAG, "prewarm failed elapsed=${Clock.System.now().toEpochMilliseconds() - startTime}ms: ${e.message}")
        }
    }

    override suspend fun resolve(
        videoId: String,
        hints: ContentHints,
        audioQuality: AudioQuality,
    ): PlaybackResource =
        resolveInternal(
            videoId = videoId,
            hints = hints,
            audioQuality = audioQuality,
            bypassCache = false,
        )

    override suspend fun refresh(
        videoId: String,
        hints: ContentHints,
        audioQuality: AudioQuality,
    ): PlaybackResource {
        YtLogger.d(TAG, "refresh requested videoId=$videoId hints=$hints")
        return resolveInternal(videoId = videoId, hints = hints, audioQuality = audioQuality, bypassCache = true)
    }

    override fun reportPlaybackFailure(
        videoId: String,
        clientName: String?,
        responseCode: Int?,
        profileId: String?,
    ) {
        resourceCacheByVideo.remove(videoId)
        val failureKeys =
            buildSet {
                profileId?.takeIf { it.isNotBlank() }?.let(::add)
                if (responseCode == 403 || isEmpty()) {
                    clientName?.takeIf { it.isNotBlank() }?.let(::add)
                }
            }
        if (failureKeys.isEmpty()) return
        val nowMs = Clock.System.now().toEpochMilliseconds()
        val expiresAt = nowMs + FAILED_PROFILE_TTL_MS
        val failures = failedProfilesByVideo.getOrPut(videoId) { mutableMapOf() }
        failureKeys.forEach { failures[it] = expiresAt }
        YtLogger.w(
            TAG,
            "playback failure recorded videoId=$videoId client=$clientName excluded=${failureKeys.joinToString()} http=$responseCode ttlMs=$FAILED_PROFILE_TTL_MS",
        )
    }

    private suspend fun resolveInternal(
        videoId: String,
        hints: ContentHints,
        audioQuality: AudioQuality,
        bypassCache: Boolean,
    ): PlaybackResource {
        try {
            val startTime = Clock.System.now().toEpochMilliseconds()
            if (!bypassCache) {
                val cached = resourceCacheByVideo[videoId]
                if (cached != null) {
                    val cacheFreshUntil = cached.expiresAtMs - CACHE_EXPIRY_SAFETY_WINDOW_MS
                    val cacheSupportsRequestedContent = hints.isExplicit != true || cached.isExplicit == true
                    if (startTime < cacheFreshUntil && cacheSupportsRequestedContent) {
                        YtLogger.d(
                            TAG,
                            "resolve cacheHit videoId=$videoId client=${cached.resource.clientName} profile=${cached.resource.profileId} expiresAtMs=${cached.expiresAtMs}",
                        )
                        return cached.resource
                    }
                    resourceCacheByVideo.remove(videoId)
                    YtLogger.d(
                        TAG,
                        if (cacheSupportsRequestedContent) {
                            "resolve cacheExpired videoId=$videoId expiresAtMs=${cached.expiresAtMs}"
                        } else {
                            "resolve cacheIncompatible videoId=$videoId cachedExplicit=${cached.isExplicit}"
                        },
                    )
                }
            } else {
                resourceCacheByVideo.remove(videoId)
                YtLogger.d(TAG, "resolve bypassCache videoId=$videoId")
            }

            val excludedClients = collectActiveFailedClients(videoId, startTime)
            YtLogger.d(TAG, "resolve start videoId=$videoId hints=$hints")
            var stream =
                extractor.extract(
                    videoId = videoId,
                    hints = hints,
                    excludedClients = excludedClients,
                    audioQuality = audioQuality,
                )
            if (stream == null && excludedClients.isNotEmpty()) {
                YtLogger.w(
                    TAG,
                    "resolve retryWithoutExclusions videoId=$videoId excluded=${excludedClients.joinToString()}",
                )
                clearVideoFailures(videoId)
                stream =
                    extractor.extract(
                        videoId = videoId,
                        hints = hints,
                        audioQuality = audioQuality,
                    )
            }
            stream
                ?: throw StreamResolveException(
                    reason =
                        if (hints.isExplicit == true) {
                            StreamResolveException.Reason.EXPLICIT_UNSUPPORTED
                        } else {
                            StreamResolveException.Reason.NO_PLAYABLE_STREAM
                        },
                    message = "No playable stream found for this track.",
                )
            val elapsed = Clock.System.now().toEpochMilliseconds() - startTime
            val playbackResource = stream.toPlaybackResource(videoId)
            cachePlaybackResource(videoId, playbackResource, startTime, hints.isExplicit)
            YtLogger.d(
                TAG,
                "resolve success videoId=$videoId client=${stream.clientName} profile=${stream.profileId} itag=${stream.itag} hasHeaders=${stream.headers.isNotEmpty()} excluded=${excludedClients.joinToString()} elapsed=${elapsed}ms",
            )
            return playbackResource
        } catch (e: CancellationException) {
            throw e
        } catch (e: StreamResolveException) {
            throw e
        } catch (e: Exception) {
            throw StreamResolveException(
                reason = StreamResolveException.Reason.NETWORK,
                message = "Unable to fetch stream data from YouTube.",
                cause = e,
            )
        }
    }

    private fun com.metrolist.shared.youtube.extraction.models.ExtractedStream.toPlaybackResource(videoId: String) =
        PlaybackResource(
            videoId = videoId,
            url = audioUrl,
            headers = headers,
            loudnessDb = loudnessDb,
            expiresAt = expiresAt,
            contentLengthBytes = contentLengthBytes,
            itag = itag,
            mimeType = mimeType,
            codecs = codecs,
            bitrate = bitrate,
            sampleRate = sampleRate,
            clientName = clientName,
            profileId = profileId,
            requireBoundedRange = requireBoundedRange,
            rangeChunkSizeBytes = rangeChunkSizeBytes,
            playbackTrackingUrl = playbackTrackingUrl,
        )

    private fun cachePlaybackResource(
        videoId: String,
        resource: PlaybackResource,
        nowMs: Long,
        isExplicit: Boolean?,
    ) {
        val expiryMs = resource.expiresAt?.toEpochMilliseconds() ?: (nowMs + FALLBACK_RESOURCE_TTL_MS)
        resourceCacheByVideo[videoId] =
            CachedPlaybackResource(
                resource = resource,
                expiresAtMs = expiryMs,
                isExplicit = isExplicit,
            )
    }

    private fun collectActiveFailedClients(
        videoId: String,
        nowMs: Long,
    ): Set<String> {
        val failures = failedProfilesByVideo[videoId] ?: return emptySet()
        val active = failures.filterValues { it > nowMs }
        failedProfilesByVideo[videoId] = active.toMutableMap()
        if (active.isEmpty()) {
            failedProfilesByVideo.remove(videoId)
            return emptySet()
        }
        return active.keys
    }

    private fun clearVideoFailures(videoId: String) {
        failedProfilesByVideo.remove(videoId)
    }
}
