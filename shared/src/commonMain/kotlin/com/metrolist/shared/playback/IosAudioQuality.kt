package com.metrolist.shared.playback

import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.StreamResolveException
import com.metrolist.shared.youtube.playback.PlaybackResource

// AVPlayer supports AAC in MP4, not YouTube's usual WebM/Opus preference.
internal fun iosPlaybackAudioQuality(setting: String): AudioQuality =
    when (runCatching { AudioQuality.valueOf(setting) }.getOrDefault(AudioQuality.AUTO)) {
        AudioQuality.LOW -> AudioQuality.LOW
        AudioQuality.AUTO, AudioQuality.HIGH, AudioQuality.MP4 -> AudioQuality.MP4
    }

internal fun ContentHints.withIosAudioCapabilities(allowHls: Boolean = false) =
    withStreamCapabilities(
        allowHls = allowHls,
        allowSabr = false,
        allowBoundedRange = false,
    )

internal suspend fun resolveIosAudioResource(
    quality: AudioQuality,
    refresh: Boolean = false,
    allowHlsFallback: Boolean = true,
    resolve: suspend (AudioQuality, Boolean, Boolean) -> PlaybackResource,
): PlaybackResource {
    suspend fun resolveAtQuality(
        requestedQuality: AudioQuality,
        allowHls: Boolean,
    ): PlaybackResource {
        val resource = resolve(requestedQuality, refresh, allowHls)
        if (requestedQuality != AudioQuality.LOW || resource.mimeType?.startsWith("audio/mp4", ignoreCase = true) == true) return resource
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
