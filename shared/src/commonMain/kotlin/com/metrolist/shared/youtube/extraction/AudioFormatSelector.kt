package com.metrolist.shared.youtube.extraction

import com.metrolist.shared.api.innertube.models.response.PlayerResponse.StreamingData.Format
import com.metrolist.shared.youtube.playback.AudioQuality

fun selectBestAudioFormat(
    formats: List<Format>,
    audioQuality: AudioQuality = AudioQuality.AUTO,
    requireUrl: Boolean = true,
): Format? {
    val validFormats = if (requireUrl) formats.filter { !it.url.isNullOrBlank() } else formats
    if (validFormats.isEmpty()) return null

    return when (audioQuality) {
        AudioQuality.LOW -> {
            validFormats
                .filter { it.mimeType.contains("audio/mp4") }
                .minByOrNull { it.bitrate }
                ?: validFormats.minByOrNull { it.bitrate }
        }

        AudioQuality.HIGH, AudioQuality.AUTO -> {
            validFormats
                .filter { it.mimeType.contains("audio/webm") }
                .maxByOrNull(::audioFormatScore)
                ?: validFormats.maxByOrNull(::audioFormatScore)
        }

        AudioQuality.VERY_HIGH -> {
            validFormats.maxByOrNull(::audioFormatScore)
        }
    }
}

internal fun audioFormatScore(format: Format): Int {
    val codecRank =
        when {
            format.mimeType.contains("audio/webm") -> 100
            format.mimeType.contains("audio/mp4") -> 50
            else -> 0
        }
    val channelBonus =
        when (format.audioChannels) {
            2 -> 50_000
            1 -> 0
            else -> 25_000
        }
    val sampleRate = format.audioSampleRate ?: 0
    val sampleRateBonus = sampleRate.coerceIn(0, 48_000) / 10

    return codecRank * 1_000_000 + channelBonus + format.bitrate + sampleRateBonus
}
