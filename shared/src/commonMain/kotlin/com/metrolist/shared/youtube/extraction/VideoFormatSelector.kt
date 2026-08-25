package com.metrolist.shared.youtube.extraction

import com.metrolist.innertubex.models.response.PlayerResponse.StreamingData.Format
import com.metrolist.shared.settings.MusicVideoQuality
import com.metrolist.shared.settings.targetHeight
import com.metrolist.shared.youtube.playback.PlaybackBandwidthMeter
import com.metrolist.shared.youtube.playback.PlaybackNetworkStateStore

private const val MAX_VIDEO_HEIGHT = 2160

fun selectBestVideoFormat(
    formats: List<Format>,
    requireUrl: Boolean = true,
    maxHeight: Int = MAX_VIDEO_HEIGHT,
    quality: MusicVideoQuality? = null,
): Format? {
    val validFormats = if (requireUrl) formats.filter { !it.url.isNullOrBlank() } else formats
    if (validFormats.isEmpty()) return null

    val requestedHeight =
        when (quality) {
            MusicVideoQuality.AUTO -> {
                val networkState = PlaybackNetworkStateStore.current
                val isCellular = networkState.scope.contains("cell", ignoreCase = true) || !networkState.connected
                val bandwidthBps = PlaybackBandwidthMeter.estimatedBandwidthBps

                val bandwidthCap =
                    when {
                        bandwidthBps >= 15_000_000L -> 2160
                        bandwidthBps >= 8_000_000L -> 1440
                        bandwidthBps >= 4_000_000L -> 1080
                        bandwidthBps >= 2_000_000L -> 720
                        else -> 480
                    }

                if (isCellular) {
                    minOf(720, bandwidthCap, maxHeight)
                } else {
                    minOf(bandwidthCap, maxHeight)
                }
            }

            null -> {
                maxHeight
            }

            else -> {
                quality.targetHeight
            }
        }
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
        ?: MusicVideoQuality.P480

internal fun videoFormatScore(format: Format): Long {
    val height = format.height ?: 0
    val codec = format.mimeType.lowercase()
    val codecRank =
        when {
            "vp09" in codec || "vp9" in codec || "video/webm" in codec -> 3L
            "avc1" in codec || "video/mp4" in codec -> 2L
            "av01" in codec -> 1L
            else -> 0L
        }
    return height.toLong() * 1_000_000_000_000L + codecRank * 1_000_000_000L + format.bitrate
}
