package com.metrolist.shared.youtube.extraction

import com.metrolist.shared.api.innertube.models.response.PlayerResponse.StreamingData.Format
import com.metrolist.shared.settings.MusicVideoQuality
import com.metrolist.shared.settings.targetHeight

private const val MAX_VIDEO_HEIGHT = 1080

fun selectBestVideoFormat(
    formats: List<Format>,
    requireUrl: Boolean = true,
    maxHeight: Int = MAX_VIDEO_HEIGHT,
    quality: MusicVideoQuality? = null,
): Format? {
    val validFormats = if (requireUrl) formats.filter { !it.url.isNullOrBlank() } else formats
    if (validFormats.isEmpty()) return null
    val requestedHeight = quality?.let { if (it == MusicVideoQuality.SMART) 360 else it.targetHeight }
    val effectiveMaxHeight = requestedHeight ?: maxHeight

    val videoFormats =
        validFormats.filter { format ->
            val height = format.height
            format.width != null && height != null && height > 0
        }
    val withinCap = videoFormats.filter { it.height!! <= effectiveMaxHeight }
    if (withinCap.isNotEmpty()) return withinCap.maxWithOrNull(compareBy(::videoFormatScore))

    // No format within the cap: degrade to the lowest resolution above it rather than dropping video.
    return videoFormats.minByOrNull { it.height ?: 0 }
}

fun selectFallbackVideoQuality(currentHeight: Int): MusicVideoQuality =
    MusicVideoQuality.entries
        .mapNotNull { quality -> quality.targetHeight?.let { height -> quality to height } }
        .filter { (_, height) -> height < currentHeight }
        .maxByOrNull { (_, height) -> height }
        ?.first
        ?: MusicVideoQuality.P144

internal fun videoFormatScore(format: Format): Long {
    val height = format.height ?: 0
    val codec = format.mimeType.lowercase()
    val codecRank =
        when {
            "av01" in codec -> 3L
            "vp09" in codec || "vp9" in codec || "video/webm" in codec -> 2L
            "avc1" in codec || "video/mp4" in codec -> 1L
            else -> 0L
        }
    return height.toLong() * 1_000_000_000_000L + codecRank * 1_000_000_000L + format.bitrate
}
