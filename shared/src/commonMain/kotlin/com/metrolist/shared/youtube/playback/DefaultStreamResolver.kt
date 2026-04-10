package com.metrolist.shared.youtube.playback

import com.metrolist.shared.youtube.extraction.InnerTubeExtractor
import com.metrolist.shared.youtube.extraction.models.ContentHints
import com.metrolist.shared.youtube.logging.YtLogger
import kotlin.time.Clock

class DefaultStreamResolver(
    private val extractor: InnerTubeExtractor,
) : StreamResolver {
    companion object {
        private const val TAG = "StreamResolver"
        private const val FAILED_PROFILE_TTL_MS = 120_000L
    }

    private val failedProfilesByVideo = mutableMapOf<String, MutableMap<String, Long>>()

    override suspend fun resolve(videoId: String, hints: ContentHints): PlaybackResource {
        try {
            val startTime = Clock.System.now().toEpochMilliseconds()
            val excludedClients = collectActiveFailedClients(videoId, startTime)
            YtLogger.d(TAG, "resolve start videoId=$videoId hints=$hints")
            var stream = extractor.extract(
                videoId = videoId,
                hints = hints,
                excludedClients = excludedClients,
            )
            if (stream == null && excludedClients.isNotEmpty()) {
                YtLogger.w(
                    TAG,
                    "resolve retryWithoutExclusions videoId=$videoId excluded=${excludedClients.joinToString()}",
                )
                clearVideoFailures(videoId)
                stream = extractor.extract(videoId = videoId, hints = hints)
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
            YtLogger.d(
                TAG,
                "resolve success videoId=$videoId client=${stream.clientName} profile=${stream.profileId} itag=${stream.itag} hasHeaders=${stream.headers.isNotEmpty()} excluded=${excludedClients.joinToString()} elapsed=${elapsed}ms",
            )
            return stream.toPlaybackResource(videoId)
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

    override suspend fun refresh(videoId: String, hints: ContentHints): PlaybackResource {
        YtLogger.d(TAG, "refresh requested videoId=$videoId hints=$hints")
        return resolve(videoId, hints)
    }

    override fun reportPlaybackFailure(videoId: String, clientName: String?, responseCode: Int?) {
        if (clientName.isNullOrBlank()) return
        val nowMs = Clock.System.now().toEpochMilliseconds()
        val expiresAt = nowMs + FAILED_PROFILE_TTL_MS
        val failures = failedProfilesByVideo.getOrPut(videoId) { mutableMapOf() }
        failures[clientName] = expiresAt
        YtLogger.w(
            TAG,
            "profile failure recorded videoId=$videoId client=$clientName http=$responseCode ttlMs=$FAILED_PROFILE_TTL_MS",
        )
    }

    private fun com.metrolist.shared.youtube.extraction.models.ExtractedStream.toPlaybackResource(videoId: String) =
        PlaybackResource(
            videoId = videoId,
            url = audioUrl,
            headers = headers,
            loudnessDb = loudnessDb,
            expiresAt = expiresAt,
            contentLengthBytes = contentLengthBytes,
            clientName = clientName,
            profileId = profileId,
            requireBoundedRange = requireBoundedRange,
            rangeChunkSizeBytes = rangeChunkSizeBytes,
        )

    private fun collectActiveFailedClients(videoId: String, nowMs: Long): Set<String> {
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
