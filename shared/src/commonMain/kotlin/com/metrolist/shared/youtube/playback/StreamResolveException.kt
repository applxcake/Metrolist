package com.metrolist.shared.youtube.playback

import kotlinx.coroutines.CancellationException

class StreamResolveException(
    val reason: Reason,
    message: String,
    cause: Throwable? = null,
    val diagnostics: StreamDiagnostics? = null,
) : IllegalStateException(message, cause) {
    enum class Reason {
        NO_PLAYABLE_STREAM,
        EXPLICIT_UNSUPPORTED,
        UNAVAILABLE,
        AGE_RESTRICTED,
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
