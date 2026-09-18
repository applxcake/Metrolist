package com.metrolist.shared.api.artwork

import com.metrolist.shared.settings.PlayerThumbnailStyle

enum class CanvasArtworkState {
    NOT_REQUESTED,
    LOADING,
    UNAVAILABLE,
    AVAILABLE,
}

fun selectAnimatedCoverUrl(
    canvasUrl: String?,
    animatedCoverUrl: String?,
    canvasState: CanvasArtworkState,
    thumbnailStyle: PlayerThumbnailStyle,
    animatedCoversEnabled: Boolean,
    reduceVisualEffects: Boolean,
    failedUrls: Set<String> = emptySet(),
): String? {
    if (!animatedCoversEnabled || reduceVisualEffects) return null
    if (thumbnailStyle != PlayerThumbnailStyle.CANVAS) return animatedCoverUrl
    return when (canvasState) {
        CanvasArtworkState.AVAILABLE -> listOfNotNull(canvasUrl, animatedCoverUrl).firstOrNull { it !in failedUrls }

        CanvasArtworkState.NOT_REQUESTED,
        CanvasArtworkState.LOADING,
        -> null

        CanvasArtworkState.UNAVAILABLE -> animatedCoverUrl?.takeUnless { it in failedUrls }
    }
}
