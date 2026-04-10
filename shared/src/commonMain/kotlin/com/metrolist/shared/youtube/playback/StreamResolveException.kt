package com.metrolist.shared.youtube.playback

class StreamResolveException(
    val reason: Reason,
    message: String,
    cause: Throwable? = null,
) : IllegalStateException(message, cause) {
    enum class Reason {
        NO_PLAYABLE_STREAM,
        EXPLICIT_UNSUPPORTED,
        NETWORK,
        UNKNOWN,
    }
}
