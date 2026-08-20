package com.metrolist.shared.api.innertube.sabr

import com.metrolist.shared.api.innertube.models.YouTubeClient
import com.metrolist.shared.api.innertube.models.response.PlayerResponse
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

@ExperimentalSabrApi
fun PlayerResponse.toSabrBootstrap(
    client: YouTubeClient,
    audioFormat: PlayerResponse.StreamingData.Format,
    poToken: String? = null,
    videoFormat: PlayerResponse.StreamingData.Format? = null,
): SabrBootstrap {
    require(client.useSabr) { "Selected player client is not configured for SABR" }
    return toSabrBootstrap(
        clientId = client.clientId.toInt(),
        clientVersion = client.clientVersion,
        audioFormat = audioFormat,
        poToken = poToken,
        requestUserAgent = client.userAgent,
        requestOrigin = sabrRequestOrigin(client.clientName),
        videoFormat = videoFormat,
    )
}

fun PlayerResponse.toSabrBootstrap(
    clientId: Int,
    clientVersion: String,
    audioFormat: PlayerResponse.StreamingData.Format,
    poToken: String? = null,
    requestUserAgent: String? = null,
    requestOrigin: String? = null,
    serverAbrStreamingUrlOverride: String? = null,
    videoFormat: PlayerResponse.StreamingData.Format? = null,
): SabrBootstrap {
    require(clientId > 0) { "SABR client ID must be positive" }
    val streaming = requireNotNull(streamingData) { "Player response has no streamingData" }
    val serverAbrStreamingUrl =
        serverAbrStreamingUrlOverride
            ?: requireNotNull(streaming.serverAbrStreamingUrl) { "Player response has no serverAbrStreamingUrl" }
    requireAllowedSabrUrl(serverAbrStreamingUrl)
    val ustreamerConfig =
        requireNotNull(
            playerConfig
                ?.mediaCommonConfig
                ?.mediaUstreamerRequestConfig
                ?.videoPlaybackUstreamerConfig,
        ) { "Player response has no videoPlaybackUstreamerConfig" }
    val discardVideo =
        streaming.adaptiveFormats
            .asSequence()
            .filterNot(PlayerResponse.StreamingData.Format::isAudio)
            .filter { it.height != null }
            .minWithOrNull(compareBy({ it.height }, { it.bitrate }))
            ?: error("Player response has no SABR video format to discard")
    val durationMs =
        audioFormat.approxDurationMs?.toLongOrNull()
            ?: videoDetails?.lengthSeconds?.toLongOrNull()?.times(1000)
            ?: error("Player response has no duration")
    require(durationMs > 0) { "Player response has an invalid duration" }
    val audioFormatId = audioFormat.toSabrFormatId()
    val discardVideoFormatId = discardVideo.toSabrFormatId()
    val selectedVideoFormatId = videoFormat?.toSabrFormatId()
    require(audioFormatId.lastModified > 0) { "SABR audio format has no last-modified identity" }
    require(discardVideoFormatId.lastModified > 0) { "SABR video format has no last-modified identity" }
    require(selectedVideoFormatId == null || selectedVideoFormatId.lastModified > 0) {
        "Selected SABR video format has no last-modified identity"
    }
    val videoId = requireNotNull(videoDetails?.videoId) { "Player response has no video ID" }

    return SabrBootstrap(
        videoId = videoId,
        serverAbrStreamingUrl = serverAbrStreamingUrl,
        videoPlaybackUstreamerConfig = decodeBase64Url(ustreamerConfig),
        clientName = clientId,
        clientVersion = clientVersion,
        audioFormat = audioFormatId,
        discardVideoFormat = discardVideoFormatId,
        discardVideoHeight = discardVideo.height ?: 144,
        selectedVideoFormat = selectedVideoFormatId,
        selectedVideoWidth = videoFormat?.width,
        selectedVideoHeight = videoFormat?.height,
        selectedVideoContentLengthBytes = videoFormat?.contentLength,
        selectedVideoMimeType = videoFormat?.mimeType?.substringBefore(';')?.trim(),
        selectedVideoBitrate = videoFormat?.bitrate,
        durationMs = durationMs,
        contentLengthBytes = audioFormat.contentLength,
        mimeType = audioFormat.mimeType.substringBefore(';').trim(),
        audioTrackId = audioFormat.audioTrack?.id,
        isDrc = audioFormat.isDrc,
        poToken = poToken?.takeIf(String::isNotBlank)?.let(::decodeBase64Url),
        requestUserAgent = requestUserAgent,
        requestOrigin = requestOrigin,
    )
}

fun sabrRequestOrigin(clientName: String): String? =
    when (clientName) {
        "WEB_REMIX" -> "https://music.youtube.com"
        "MWEB" -> "https://m.youtube.com"
        "WEB" -> "https://www.youtube.com"
        else -> null
    }

internal fun SabrFormatId.matches(other: SabrFormatId): Boolean =
    itag == other.itag &&
        (other.lastModified == 0L || lastModified == other.lastModified) &&
        (other.xtags.isNullOrEmpty() || xtags == other.xtags)

fun requireAllowedSabrUrl(value: String): String {
    val url = runCatching { Url(value) }.getOrElse { throw SabrProtocolException("Invalid SABR streaming URL") }
    val host = url.host.lowercase()
    if (url.protocol != URLProtocol.HTTPS || (host != "googlevideo.com" && !host.endsWith(".googlevideo.com"))) {
        throw SabrProtocolException("SABR streaming URL is not an HTTPS googlevideo endpoint")
    }
    return value
}

private fun PlayerResponse.StreamingData.Format.toSabrFormatId(): SabrFormatId =
    SabrFormatId(
        itag = itag,
        lastModified = lastModified?.toLongOrNull() ?: 0,
        xtags = xtags,
    )

@OptIn(ExperimentalEncodingApi::class)
private fun decodeBase64Url(value: String): ByteArray {
    val standard = value.replace('-', '+').replace('_', '/')
    val padded = standard.padEnd(standard.length + (4 - standard.length % 4) % 4, '=')
    return runCatching { Base64.decode(padded) }
        .getOrElse { throw IllegalArgumentException("Player response has an invalid ustreamer config", it) }
}
