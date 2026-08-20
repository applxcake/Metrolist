package com.metrolist.shared.api.innertube

enum class InnerTubeLogLevel {
    DEBUG,
    INFO,
    WARN,
    ERROR,
}

data class InnerTubeLogEvent(
    val level: InnerTubeLogLevel,
    val tag: String,
    val message: String,
    val mediaId: String? = null,
    val details: Map<String, String> = emptyMap(),
    val error: Throwable? = null,
)

fun interface InnerTubeLogger {
    fun log(event: InnerTubeLogEvent)

    companion object {
        val NONE = InnerTubeLogger {}
    }
}

fun InnerTubeLogger.d(
    tag: String,
    message: String,
    mediaId: String? = null,
    details: Map<String, String> = emptyMap(),
) = log(InnerTubeLogEvent(InnerTubeLogLevel.DEBUG, tag, message, mediaId, details))

fun InnerTubeLogger.i(
    tag: String,
    message: String,
    mediaId: String? = null,
    details: Map<String, String> = emptyMap(),
) = log(InnerTubeLogEvent(InnerTubeLogLevel.INFO, tag, message, mediaId, details))

fun InnerTubeLogger.w(
    tag: String,
    message: String,
    mediaId: String? = null,
    details: Map<String, String> = emptyMap(),
    error: Throwable? = null,
) = log(InnerTubeLogEvent(InnerTubeLogLevel.WARN, tag, message, mediaId, details, error))

fun InnerTubeLogger.e(
    tag: String,
    message: String,
    mediaId: String? = null,
    details: Map<String, String> = emptyMap(),
    error: Throwable? = null,
) = log(InnerTubeLogEvent(InnerTubeLogLevel.ERROR, tag, message, mediaId, details, error))
