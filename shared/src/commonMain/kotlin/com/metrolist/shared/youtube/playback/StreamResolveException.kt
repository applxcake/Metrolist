package com.metrolist.shared.youtube.playback

import com.metrolist.shared.playback.PlaybackFailureCategory
import kotlinx.coroutines.CancellationException

private fun playbackFailureCategory(reason: StreamResolveException.Reason): PlaybackFailureCategory =
    when (reason) {
        StreamResolveException.Reason.NETWORK -> PlaybackFailureCategory.NETWORK

        StreamResolveException.Reason.UNAVAILABLE,
        StreamResolveException.Reason.EXPLICIT_UNSUPPORTED,
        StreamResolveException.Reason.AGE_RESTRICTED,
        StreamResolveException.Reason.NO_MUSIC_VIDEO,
        -> PlaybackFailureCategory.UNAVAILABLE

        StreamResolveException.Reason.NO_PLAYABLE_STREAM -> PlaybackFailureCategory.PLAYABILITY

        StreamResolveException.Reason.UNKNOWN -> PlaybackFailureCategory.UNKNOWN
    }

class StreamResolveException(
    val reason: Reason,
    message: String,
    cause: Throwable? = null,
    val diagnostics: StreamDiagnostics? = null,
    val category: PlaybackFailureCategory = playbackFailureCategory(reason),
) : IllegalStateException(message, cause) {
    enum class Reason {
        NO_PLAYABLE_STREAM,
        EXPLICIT_UNSUPPORTED,
        UNAVAILABLE,
        AGE_RESTRICTED,
        NO_MUSIC_VIDEO,
        NETWORK,
        UNKNOWN,
    }
}

fun Throwable.shouldReportPlaybackFailure(): Boolean {
    var current: Throwable? = this
    while (current != null) {
        if (current is CancellationException) return false
        // Network exception types differ between Ktor and each platform.
        if (current::class.simpleName in TRANSIENT_CONNECTIVITY_FAILURES) return false
        if (current is StreamResolveException &&
            current.reason in
            setOf(
                StreamResolveException.Reason.UNAVAILABLE,
                StreamResolveException.Reason.AGE_RESTRICTED,
                StreamResolveException.Reason.NO_MUSIC_VIDEO,
            )
        ) {
            return false
        }
        current = current.cause?.takeUnless { it === current }
    }
    return true
}

private val TRANSIENT_CONNECTIVITY_FAILURES =
    setOf(
        "ConnectException",
        "ConnectTimeoutException",
        "HttpRequestTimeoutException",
        "NoRouteToHostException",
        "SocketTimeoutException",
        "UnknownHostException",
        "UnresolvedAddressException",
    )
