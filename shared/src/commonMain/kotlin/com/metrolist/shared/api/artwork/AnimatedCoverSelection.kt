package com.metrolist.shared.api.artwork

import com.metrolist.shared.settings.PlayerThumbnailStyle
import com.metrolist.shared.settings.YouTubeCanvasMode
import kotlin.random.Random

enum class CanvasArtworkState {
    NOT_REQUESTED,
    LOADING,
    UNAVAILABLE,
    AVAILABLE,
}

enum class CanvasContentSource {
    SPOTIFY_CANVAS,
    YOUTUBE_MUSIC_VIDEO,
    APPLE_MUSIC,
    ;

    companion object {
        val defaultOrder = listOf(YOUTUBE_MUSIC_VIDEO, SPOTIFY_CANVAS, APPLE_MUSIC)

        fun parseOrder(csv: String): List<CanvasContentSource> {
            val parsed = csv.split(",").mapNotNull { token -> entries.find { it.name == token.trim() } }
            return (parsed + defaultOrder).distinct()
        }

        fun serialize(order: List<CanvasContentSource>): String =
            order.distinct().filter { it in defaultOrder }.joinToString(",") { it.name }
    }
}

data class YouTubeCanvasClip(
    val startMs: Long,
    val endMs: Long,
)

fun youtubeCanvasPlaybackClips(
    mode: YouTubeCanvasMode,
    durationMs: Long?,
    randomStart: (Long) -> Long = Random::nextLong,
): List<YouTubeCanvasClip> =
    when (mode) {
        YouTubeCanvasMode.SHORT_CLIPS -> youtubeCanvasClips(durationMs, randomStart)
        YouTubeCanvasMode.FULL_VIDEO -> emptyList()
    }

fun youtubeCanvasClips(
    durationMs: Long?,
    randomStart: (Long) -> Long = Random::nextLong,
): List<YouTubeCanvasClip> {
    val duration = durationMs?.takeIf { it > 0L } ?: return emptyList()
    val clipLength = 3_000L.coerceAtMost(duration)
    val latestStart = (duration - clipLength).coerceAtLeast(0L)
    return List(4) {
        val start = if (latestStart > 0L) randomStart(latestStart + 1L).coerceIn(0L, latestStart) else 0L
        YouTubeCanvasClip(start, start + clipLength)
    }
}

fun selectAnimatedCoverUrl(
    canvasUrl: String?,
    musicVideoUrl: String?,
    animatedCoverUrl: String?,
    canvasState: CanvasArtworkState,
    thumbnailStyle: PlayerThumbnailStyle,
    animatedCoversEnabled: Boolean,
    failedUrls: Set<String> = emptySet(),
    contentOrder: List<CanvasContentSource> = CanvasContentSource.defaultOrder,
): String? {
    if (!animatedCoversEnabled) return null
    if (thumbnailStyle != PlayerThumbnailStyle.CANVAS) return animatedCoverUrl?.takeUnless { it in failedUrls }
    for (source in contentOrder) {
        val url =
            when (source) {
                CanvasContentSource.SPOTIFY_CANVAS -> canvasUrl.takeIf { canvasState == CanvasArtworkState.AVAILABLE }
                CanvasContentSource.YOUTUBE_MUSIC_VIDEO -> musicVideoUrl
                CanvasContentSource.APPLE_MUSIC -> animatedCoverUrl
            }
        url?.takeUnless { it in failedUrls }?.let { return it }
    }
    return null
}
