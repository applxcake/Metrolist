package com.metrolist.shared.api.artwork

import com.metrolist.shared.settings.PlayerThumbnailStyle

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

fun selectAnimatedCoverUrl(
    canvasUrl: String?,
    musicVideoUrl: String?,
    animatedCoverUrl: String?,
    canvasState: CanvasArtworkState,
    thumbnailStyle: PlayerThumbnailStyle,
    animatedCoversEnabled: Boolean,
    reduceVisualEffects: Boolean,
    failedUrls: Set<String> = emptySet(),
    contentOrder: List<CanvasContentSource> = CanvasContentSource.defaultOrder,
): String? {
    if (!animatedCoversEnabled || reduceVisualEffects) return null
    if (thumbnailStyle != PlayerThumbnailStyle.CANVAS) return animatedCoverUrl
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
