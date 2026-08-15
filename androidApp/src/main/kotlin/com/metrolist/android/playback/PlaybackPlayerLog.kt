package com.metrolist.android.playback

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import com.metrolist.android.playback.sabr.SabrPlaybackTelemetry
import com.metrolist.shared.api.innertube.sabr.findSabrProtocolException
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.youtube.playback.PlaybackErrorMessages
import com.metrolist.shared.youtube.playback.PlaybackResource
import com.metrolist.shared.youtube.playback.toPlaybackLogDetails

internal fun playbackStateName(state: Int): String =
    when (state) {
        Player.STATE_IDLE -> "IDLE (no media loaded)"
        Player.STATE_BUFFERING -> "BUFFERING (waiting for audio data)"
        Player.STATE_READY -> "READY (able to play)"
        Player.STATE_ENDED -> "ENDED (reached the end of the track)"
        else -> "UNKNOWN($state)"
    }

internal fun playWhenReadyReasonName(reason: Int): String =
    when (reason) {
        Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST -> "user request"
        Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS -> "audio focus loss"
        Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY -> "audio becoming noisy"
        Player.PLAY_WHEN_READY_CHANGE_REASON_REMOTE -> "remote / MediaSession command"
        Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM -> "end of media item"
        Player.PLAY_WHEN_READY_CHANGE_REASON_SUPPRESSED_TOO_LONG -> "playback suppressed too long"
        else -> "reason $reason"
    }

internal fun discontinuityReasonName(reason: Int): String =
    when (reason) {
        Player.DISCONTINUITY_REASON_AUTO_TRANSITION -> "auto transition to the next item"
        Player.DISCONTINUITY_REASON_SEEK -> "seek"
        Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT -> "seek adjustment"
        Player.DISCONTINUITY_REASON_SKIP -> "skip"
        Player.DISCONTINUITY_REASON_REMOVE -> "item removed"
        Player.DISCONTINUITY_REASON_INTERNAL -> "internal player reset"
        else -> "reason $reason"
    }

internal fun mediaTransitionReasonName(reason: Int): String =
    when (reason) {
        Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT -> "repeat"
        Player.MEDIA_ITEM_TRANSITION_REASON_AUTO -> "automatic advance"
        Player.MEDIA_ITEM_TRANSITION_REASON_SEEK -> "seek to another item"
        Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED -> "queue changed"
        else -> "reason $reason"
    }

internal fun describePlaybackException(
    error: PlaybackException,
    resource: PlaybackResource? = null,
): String {
    val http =
        generateSequence<Throwable>(error) { current -> current.cause?.takeUnless { it === current } }
            .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
            .firstOrNull()
    val sabr = error.findSabrProtocolException()
    val codeName = PlaybackException.getErrorCodeName(error.errorCode)
    return buildString {
        append("Player error $codeName (${error.errorCode}).")
        when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> {
                append(" The media CDN returned a bad HTTP status.")
            }

            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED -> {
                append(" The network connection to the media CDN failed.")
            }

            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> {
                append(" Timed out while downloading audio.")
            }

            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            -> {
                append(" The audio container could not be parsed.")
            }

            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED -> {
                append(" The audio decoder failed to start for this stream format.")
            }

            PlaybackException.ERROR_CODE_IO_UNSPECIFIED -> {
                append(" An unspecified I/O error occurred while reading media.")
            }
        }
        http?.let { append(" ").append(PlaybackErrorMessages.httpStatus(it.responseCode)) }
        sabr?.let { append(" ").append(PlaybackErrorMessages.describe(it)) }
        if (http == null && sabr == null) {
            append(" ").append(PlaybackErrorMessages.describe(error))
        }
        resource?.let {
            append(" Active stream: ${if (it.isSabr) "SABR" else "Direct"} ${it.clientName}/${it.profileId}")
            it.itag?.let { itag -> append(" itag $itag") }
            it.mimeType?.let { mime -> append(" $mime") }
            append('.')
        }
    }
}

internal fun playbackExceptionLogDetails(
    error: PlaybackException,
    resource: PlaybackResource? = null,
): Map<String, String> {
    val http =
        generateSequence<Throwable>(error) { current -> current.cause?.takeUnless { it === current } }
            .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
            .firstOrNull()
    val sabr = error.findSabrProtocolException()
    return buildMap {
        put("playerErrorCode", error.errorCode.toString())
        put("playerErrorName", PlaybackException.getErrorCodeName(error.errorCode))
        http?.let { invalid ->
            put("http", invalid.responseCode.toString())
            invalid.dataSpec.uri.host
                ?.let { put("urlHost", it) }
            put("httpMethod", invalid.dataSpec.httpMethod.toString())
            if (invalid.dataSpec.position != 0L) put("bytePosition", invalid.dataSpec.position.toString())
            if (invalid.dataSpec.length != C.LENGTH_UNSET.toLong()) {
                put("byteLength", invalid.dataSpec.length.toString())
            }
            invalid.headerFields.keys
                .filterNotNull()
                .filter { header ->
                    val lower = header.lowercase()
                    lower != "cookie" && lower != "set-cookie" && lower != "authorization"
                }.sorted()
                .takeIf { it.isNotEmpty() }
                ?.let { put("httpResponseHeaderKeys", it.joinToString(",")) }
            invalid.headerFields.entries
                .firstOrNull { "content-type".equals(it.key, ignoreCase = true) }
                ?.value
                ?.firstOrNull()
                ?.let { put("httpContentType", it) }
        }
        sabr?.let { put("sabrKind", it.kind.name) }
        resource?.let { putAll(it.toPlaybackLogDetails()) }
    }
}

internal fun playerRuntimeLogDetails(
    player: ExoPlayer?,
    resource: PlaybackResource?,
    song: SongItem?,
    sabrTelemetry: SabrPlaybackTelemetry? = null,
    extra: Map<String, String> = emptyMap(),
): Map<String, String> =
    buildMap {
        putAll(extra)
        song?.let { putAll(it.toPlaybackLogDetails()) }
        resource?.let { putAll(it.toPlaybackLogDetails()) }
        sabrTelemetry?.let { putAll(it.toPlaybackLogDetails()) }
        if (player == null) return@buildMap
        put("playWhenReady", player.playWhenReady.toString())
        put("playbackState", playbackStateName(player.playbackState))
        put("isPlaying", player.isPlaying.toString())
        put("positionMs", player.currentPosition.toString())
        put("durationMs", player.duration.toString())
        put("bufferedPositionMs", player.bufferedPosition.toString())
        put("totalBufferedDurationMs", player.totalBufferedDuration.toString())
        put("speed", player.playbackParameters.speed.toString())
        put("repeatMode", player.repeatMode.toString())
        put("mediaItemIndex", player.currentMediaItemIndex.toString())
        put("mediaItemCount", player.mediaItemCount.toString())
        player.audioFormat?.let { putAll(it.toPlaybackFormatLogDetails("audio")) }
        player.videoFormat?.let { putAll(it.toPlaybackFormatLogDetails("video")) }
    }

internal fun SabrPlaybackTelemetry.toPlaybackLogDetails(): Map<String, String> =
    buildMap {
        put("sabrTokenSource", tokenSource.name)
        put("sabrTokenProfile", tokenProfile.name)
        put("sabrTokenRefreshCount", tokenRefreshCount.toString())
        protectionStatus?.let { put("sabrTelemetryProtection", it.toString()) }
        protectionMaxRetries?.let { put("sabrTelemetryProtectionMaxRetries", it.toString()) }
        put("sabrUmpRequests", umpRequestCount.toString())
        put("sabrSegments", segmentCount.toString())
        firstSegmentSequence?.let { put("sabrFirstSequence", it.toString()) }
        lastSegmentSequence?.let { put("sabrLastSequence", it.toString()) }
        put("sabrDownloadedTimeMs", downloadedTimeMs.toString())
        put("sabrTransientRetries", transientRetryCount.toString())
        put("sabrNoProgressRequests", noProgressRequestCount.toString())
        put("sabrBytesTransferred", bytesTransferred.toString())
    }

internal fun ExoMusicPlayer.StreamFailure.toPlaybackLogDetails(): Map<String, String> =
    buildMap {
        responseCode?.let { put("http", it.toString()) }
        urlHost?.let { put("urlHost", it) }
        rangeHeader?.let { put("range", it) }
        sabrFailureKind?.let { put("sabrKind", it.name) }
        put("playbackGeneration", playbackGeneration.toString())
    }

private fun Format.toPlaybackFormatLogDetails(prefix: String): Map<String, String> =
    buildMap {
        id?.let { put("${prefix}FormatId", it) }
        sampleMimeType?.let { put("${prefix}Mime", it) }
        codecs?.let { put("${prefix}Codecs", it) }
        if (bitrate != Format.NO_VALUE) put("${prefix}Bitrate", bitrate.toString())
        if (sampleRate != Format.NO_VALUE) put("${prefix}SampleRate", sampleRate.toString())
        if (channelCount != Format.NO_VALUE) put("${prefix}Channels", channelCount.toString())
        if (width != Format.NO_VALUE) put("${prefix}Width", width.toString())
        if (height != Format.NO_VALUE) put("${prefix}Height", height.toString())
        containerMimeType?.let { put("${prefix}Container", it) }
    }
