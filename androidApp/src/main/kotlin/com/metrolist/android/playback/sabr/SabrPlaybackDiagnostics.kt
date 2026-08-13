package com.metrolist.android.playback.sabr

import com.metrolist.shared.api.innertube.sabr.SabrResponseDiagnostics
import java.util.concurrent.ConcurrentHashMap

enum class PlaybackTokenSource {
    NONE,
    ANDROID_WEBVIEW,
}

enum class PlaybackTokenProfile {
    NONE,
    GVS,
}

data class SabrPlaybackTelemetry(
    val tokenSource: PlaybackTokenSource = PlaybackTokenSource.NONE,
    val tokenProfile: PlaybackTokenProfile = PlaybackTokenProfile.NONE,
    val tokenRefreshCount: Int = 0,
    val protectionStatus: Int? = null,
    val protectionMaxRetries: Int? = null,
    val umpRequestCount: Int = 0,
    val segmentCount: Int = 0,
    val firstSegmentSequence: Int? = null,
    val lastSegmentSequence: Int? = null,
    val downloadedTimeMs: Long = 0,
    val transientRetryCount: Int = 0,
    val noProgressRequestCount: Int = 0,
    val bytesTransferred: Long = 0,
)

class SabrPlaybackDiagnostics {
    private val states = ConcurrentHashMap<String, State>()

    fun begin(
        videoId: String,
        profileId: String,
        preserveExisting: Boolean = false,
    ) {
        states.compute(videoId) { _, existing ->
            existing
                ?.takeIf { preserveExisting }
                ?.apply { beginProfile(profileId) }
                ?: State(tokenized = profileId.endsWith("__po"))
        }
    }

    fun recordResponse(
        videoId: String,
        diagnostics: SabrResponseDiagnostics,
    ) {
        states.getOrPut(videoId, ::State).recordResponse(diagnostics)
    }

    fun recordBytes(
        videoId: String,
        count: Int,
    ) {
        states.getOrPut(videoId, ::State).recordBytes(count)
    }

    fun recordTokenRefresh(videoId: String) {
        states.getOrPut(videoId, ::State).recordTokenRefresh()
    }

    fun snapshot(videoId: String): SabrPlaybackTelemetry? = states[videoId]?.snapshot()

    fun clear(videoId: String) {
        states.remove(videoId)
    }

    private class State(
        tokenized: Boolean = false,
    ) {
        private var tokenized = tokenized
        private var tokenRefreshCount = 0
        private var protectionStatus: Int? = null
        private var protectionMaxRetries: Int? = null
        private var umpRequestCount = 0
        private var segmentCount = 0
        private var requestCountOffset = 0
        private var segmentCountOffset = 0
        private var currentRequestCount = 0
        private var currentSegmentCount = 0
        private var lastRequestNumber: Int? = null
        private var firstSegmentSequence: Int? = null
        private var lastSegmentSequence: Int? = null
        private var downloadedTimeMs = 0L
        private var transientRetryCount = 0
        private var noProgressRequestCount = 0
        private var bytesTransferred = 0L

        @Synchronized
        fun beginProfile(profileId: String) {
            tokenized = tokenized || profileId.endsWith("__po")
        }

        @Synchronized
        fun recordResponse(diagnostics: SabrResponseDiagnostics) {
            if (diagnostics.requestNumber == 0 && lastRequestNumber != null) {
                requestCountOffset += currentRequestCount
                segmentCountOffset += currentSegmentCount
                currentRequestCount = 0
                currentSegmentCount = 0
            }
            currentRequestCount = maxOf(currentRequestCount, diagnostics.requestNumber + 1)
            currentSegmentCount = maxOf(currentSegmentCount, diagnostics.cumulativeSegmentCount)
            umpRequestCount = requestCountOffset + currentRequestCount
            segmentCount = segmentCountOffset + currentSegmentCount
            lastRequestNumber = diagnostics.requestNumber
            diagnostics.receivedSequences.minOrNull()?.let { sequence ->
                firstSegmentSequence = firstSegmentSequence?.let { minOf(it, sequence) } ?: sequence
            }
            diagnostics.receivedSequences.maxOrNull()?.let { sequence ->
                lastSegmentSequence = lastSegmentSequence?.let { maxOf(it, sequence) } ?: sequence
            }
            diagnostics.bufferedRanges
                .maxOfOrNull { range -> range.startTimeMs + range.durationMs }
                ?.let { positionMs ->
                    downloadedTimeMs = maxOf(downloadedTimeMs, positionMs)
                }
            transientRetryCount = maxOf(transientRetryCount, diagnostics.transientRetryCount)
            noProgressRequestCount = maxOf(noProgressRequestCount, diagnostics.noProgressRequestCount)
            diagnostics.protectionStatus?.let { protectionStatus = it }
            diagnostics.protectionMaxRetries?.let { protectionMaxRetries = it }
        }

        @Synchronized
        fun recordBytes(count: Int) {
            bytesTransferred += count.coerceAtLeast(0)
        }

        @Synchronized
        fun recordTokenRefresh() {
            tokenRefreshCount++
        }

        @Synchronized
        fun snapshot() =
            SabrPlaybackTelemetry(
                tokenSource = if (tokenized) PlaybackTokenSource.ANDROID_WEBVIEW else PlaybackTokenSource.NONE,
                tokenProfile = if (tokenized) PlaybackTokenProfile.GVS else PlaybackTokenProfile.NONE,
                tokenRefreshCount = tokenRefreshCount,
                protectionStatus = protectionStatus,
                protectionMaxRetries = protectionMaxRetries,
                umpRequestCount = umpRequestCount,
                segmentCount = segmentCount,
                firstSegmentSequence = firstSegmentSequence,
                lastSegmentSequence = lastSegmentSequence,
                downloadedTimeMs = downloadedTimeMs,
                transientRetryCount = transientRetryCount,
                noProgressRequestCount = noProgressRequestCount,
                bytesTransferred = bytesTransferred,
            )
    }
}
