package com.metrolist.shared.youtube.playback

import io.ktor.http.Url
import kotlin.random.Random

data class PlaybackTrackingData(
    val clientPlaybackNonce: String,
    val playbackUrl: String?,
    val watchtimeUrl: String?,
    val scheduledFlushWalltimeSeconds: List<Int>?,
    val defaultFlushIntervalSeconds: Int?,
    val resolvedAtEpochMs: Long,
)

internal fun generateClientPlaybackNonce(): String =
    buildString(CLIENT_PLAYBACK_NONCE_LENGTH) {
        repeat(CLIENT_PLAYBACK_NONCE_LENGTH) {
            append(CLIENT_PLAYBACK_NONCE_ALPHABET[Random.nextInt(CLIENT_PLAYBACK_NONCE_ALPHABET.length)])
        }
    }

internal fun appendClientPlaybackNonce(
    url: String,
    clientPlaybackNonce: String,
): String {
    requireValidClientPlaybackNonce(clientPlaybackNonce)
    val parsed = runCatching { Url(url) }.getOrNull() ?: return url
    val isGoogleVideo = parsed.host == GOOGLEVIDEO_HOST || parsed.host.endsWith(".$GOOGLEVIDEO_HOST")
    if (!isGoogleVideo || parsed.parameters.contains(CLIENT_PLAYBACK_NONCE_PARAMETER)) return url
    return url + (if ('?' in url) '&' else '?') + "$CLIENT_PLAYBACK_NONCE_PARAMETER=$clientPlaybackNonce"
}

internal fun replaceClientPlaybackNonce(
    url: String,
    clientPlaybackNonce: String,
): String {
    requireValidClientPlaybackNonce(clientPlaybackNonce)
    val parsed = runCatching { Url(url) }.getOrNull() ?: return url
    val isGoogleVideo = parsed.host == GOOGLEVIDEO_HOST || parsed.host.endsWith(".$GOOGLEVIDEO_HOST")
    if (!isGoogleVideo) return url
    val existing = CLIENT_PLAYBACK_NONCE_REGEX.find(url)
    if (existing == null) return appendClientPlaybackNonce(url, clientPlaybackNonce)
    val separator = existing.groupValues[1]
    return url.replaceRange(existing.range, "$separator$CLIENT_PLAYBACK_NONCE_PARAMETER=$clientPlaybackNonce")
}

internal fun PlaybackResource.withFreshClientPlaybackNonce(): PlaybackResource =
    withClientPlaybackNonce(generateClientPlaybackNonce())

internal fun PlaybackResource.withClientPlaybackNonce(clientPlaybackNonce: String): PlaybackResource {
    requireValidClientPlaybackNonce(clientPlaybackNonce)
    val tracking = playbackTracking ?: return this
    return copy(
        url = replaceClientPlaybackNonce(url, clientPlaybackNonce),
        videoUrl = videoUrl?.let { replaceClientPlaybackNonce(it, clientPlaybackNonce) },
        playbackTracking = tracking.copy(clientPlaybackNonce = clientPlaybackNonce),
        sabrBootstrap =
            sabrBootstrap?.copy(
                serverAbrStreamingUrl = replaceClientPlaybackNonce(sabrBootstrap.serverAbrStreamingUrl, clientPlaybackNonce),
            ),
    )
}

private fun requireValidClientPlaybackNonce(clientPlaybackNonce: String) {
    require(clientPlaybackNonce.isNotEmpty() && clientPlaybackNonce.all { it in CLIENT_PLAYBACK_NONCE_ALPHABET }) {
        "Invalid client playback nonce"
    }
}

private const val CLIENT_PLAYBACK_NONCE_LENGTH = 16
private const val CLIENT_PLAYBACK_NONCE_ALPHABET = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-_"
private const val CLIENT_PLAYBACK_NONCE_PARAMETER = "cpn"
private const val GOOGLEVIDEO_HOST = "googlevideo.com"
private val CLIENT_PLAYBACK_NONCE_REGEX = Regex("([?&])cpn=[^&]*")
