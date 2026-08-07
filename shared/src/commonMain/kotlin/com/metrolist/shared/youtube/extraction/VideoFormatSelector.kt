package com.metrolist.shared.youtube.extraction

import com.metrolist.shared.api.innertube.models.response.PlayerResponse.StreamingData.Format

private const val MAX_VIDEO_HEIGHT = 1080

fun selectBestVideoFormat(
    formats: List<Format>,
    requireUrl: Boolean = true,
    maxHeight: Int = MAX_VIDEO_HEIGHT,
): Format? {
    val validFormats = if (requireUrl) formats.filter { !it.url.isNullOrBlank() } else formats
    if (validFormats.isEmpty()) return null

    val combined = validFormats.filter { it.width != null && it.audioChannels != null }
    if (combined.isNotEmpty()) {
        val withinCap = combined.filter { it.height != null && it.height > 0 && it.height <= maxHeight }
        if (withinCap.isNotEmpty()) return withinCap.maxWithOrNull(compareBy(::videoFormatScore))
        return combined.filter { it.height != null && it.height > 0 }.minByOrNull { it.height ?: 0 }
    }

    val videoOnly = validFormats.filter { it.width != null }
    val withinCap = videoOnly.filter { it.height != null && it.height > 0 && it.height <= maxHeight }
    if (withinCap.isNotEmpty()) return withinCap.maxWithOrNull(compareBy(::videoFormatScore))

    // No format within the cap: degrade to the lowest resolution above it rather than dropping video.
    return videoOnly.filter { it.height != null && it.height > 0 }.minByOrNull { it.height ?: 0 }
}

internal fun videoFormatScore(format: Format): Int {
    val height = format.height ?: 0
    val codecRank =
        when {
            format.mimeType.contains("video/webm") -> 2_000
            format.mimeType.contains("video/mp4") -> 1_000
            else -> 0
        }
    return height * 1_000_000 + codecRank * 1_000 + (format.bitrate / 10)
}
