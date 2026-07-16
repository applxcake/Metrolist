package com.metrolist.shared.youtube.playback

import kotlinx.coroutines.CancellationException

class StreamResolveException(
    val reason: Reason,
    message: String,
    cause: Throwable? = null,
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
