package com.metrolist.shared.playback

import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.StreamResolveException
import com.metrolist.shared.youtube.playback.PlaybackResource

// Enable only in a device-validation build. YouTube WebM must pass through the Opus remux capture.
internal const val IOS_OPUS_PLAYBACK_ENABLED = false
internal const val IOS_OPUS_MAX_INPUT_BYTES = 32L * 1024 * 1024

internal fun PlaybackResource.isWebmOpus(): Boolean =
    isDirectFile && mimeType?.substringBefore(';')?.equals("audio/webm", ignoreCase = true) == true &&
        codecs?.trim()?.equals("opus", ignoreCase = true) == true

internal fun iosPlaybackAudioQuality(
    setting: String,
    opusEnabled: Boolean = IOS_OPUS_PLAYBACK_ENABLED,
): AudioQuality =
    when (runCatching { AudioQuality.valueOf(setting) }.getOrDefault(AudioQuality.AUTO)) {
        AudioQuality.LOW -> AudioQuality.LOW
        AudioQuality.AUTO -> if (opusEnabled) AudioQuality.AUTO else AudioQuality.MP4
        AudioQuality.HIGH -> if (opusEnabled) AudioQuality.HIGH else AudioQuality.MP4
        AudioQuality.MP4 -> AudioQuality.MP4
    }

internal fun ContentHints.withIosAudioCapabilities(allowHls: Boolean = false) =
    withStreamCapabilities(
        allowHls = allowHls,
        allowSabr = false,
        allowBoundedRange = IOS_OPUS_PLAYBACK_ENABLED,
    )

internal suspend fun resolveIosAudioResource(
    quality: AudioQuality,
    refresh: Boolean = false,
    allowHlsFallback: Boolean = true,
    opusEnabled: Boolean = IOS_OPUS_PLAYBACK_ENABLED,
    resolve: suspend (AudioQuality, Boolean, Boolean) -> PlaybackResource,
): PlaybackResource {
    suspend fun resolveAtQuality(
        requestedQuality: AudioQuality,
        allowHls: Boolean,
    ): PlaybackResource {
        val resource = resolve(requestedQuality, refresh, allowHls)
        if (requestedQuality != AudioQuality.LOW || resource.mimeType?.startsWith("audio/mp4", ignoreCase = true) == true ||
            (opusEnabled && resource.isWebmOpus())
        ) {
            return resource
        }
        return resolve(AudioQuality.MP4, refresh, allowHls)
    }

    return try {
        resolveAtQuality(quality, allowHls = false)
    } catch (error: StreamResolveException) {
        if (!allowHlsFallback ||
            error.reason !in
            setOf(
                StreamResolveException.Reason.NO_PLAYABLE_STREAM,
                StreamResolveException.Reason.EXPLICIT_UNSUPPORTED,
            )
        ) {
            throw error
        }
        resolveAtQuality(quality, allowHls = true)
    }
}
