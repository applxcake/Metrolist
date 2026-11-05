package com.metrolist.shared.api.lyrics

import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException

enum class LyricsTranslationFailure {
    EMPTY_RESPONSE,
    INVALID_RESPONSE,
    INCOMPLETE_RESPONSE,
    TIMEOUT,
    REQUEST_FAILED,
}

internal class LyricsTranslationException(
    val failure: LyricsTranslationFailure,
    message: String,
) : IllegalStateException(message)

internal fun Throwable.lyricsTranslationFailure(): LyricsTranslationFailure =
    when (this) {
        is LyricsTranslationException -> failure
        is HttpRequestTimeoutException, is SocketTimeoutException, is ConnectTimeoutException -> LyricsTranslationFailure.TIMEOUT
        else -> LyricsTranslationFailure.REQUEST_FAILED
    }
