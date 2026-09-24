package com.metrolist.shared.playback

import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.shared.youtube.playback.PlaybackResource

// AVPlayer supports AAC in MP4, not YouTube's usual WebM/Opus preference.
internal fun iosPlaybackAudioQuality(setting: String): AudioQuality =
    when (runCatching { AudioQuality.valueOf(setting) }.getOrDefault(AudioQuality.AUTO)) {
        AudioQuality.LOW -> AudioQuality.LOW
        AudioQuality.AUTO, AudioQuality.HIGH, AudioQuality.MP4 -> AudioQuality.MP4
    }

internal suspend fun resolveIosAudioResource(
    quality: AudioQuality,
    refresh: Boolean = false,
    resolve: suspend (AudioQuality, Boolean) -> PlaybackResource,
): PlaybackResource {
    val resource = resolve(quality, refresh)
    if (quality != AudioQuality.LOW || resource.mimeType?.startsWith("audio/mp4", ignoreCase = true) == true) return resource
    return resolve(AudioQuality.MP4, refresh)
}
