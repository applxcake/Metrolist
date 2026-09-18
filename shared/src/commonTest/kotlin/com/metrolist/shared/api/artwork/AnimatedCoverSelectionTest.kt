package com.metrolist.shared.api.artwork

import com.metrolist.shared.settings.PlayerThumbnailStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AnimatedCoverSelectionTest {
    @Test
    fun `Canvas waits then falls back to Apple and static`() {
        assertNull(
            selectAnimatedCoverUrl(
                canvasUrl = null,
                animatedCoverUrl = "apple",
                canvasState = CanvasArtworkState.LOADING,
                thumbnailStyle = PlayerThumbnailStyle.CANVAS,
                animatedCoversEnabled = true,
                reduceVisualEffects = false,
            ),
        )
        assertEquals(
            "apple",
            selectAnimatedCoverUrl(null, "apple", CanvasArtworkState.UNAVAILABLE, PlayerThumbnailStyle.CANVAS, true, false),
        )
        assertNull(
            selectAnimatedCoverUrl(null, null, CanvasArtworkState.UNAVAILABLE, PlayerThumbnailStyle.CANVAS, true, false),
        )
    }

    @Test
    fun `playback failures advance through each source and reset for a new track`() {
        assertEquals(
            "apple",
            selectAnimatedCoverUrl(
                "canvas",
                "apple",
                CanvasArtworkState.AVAILABLE,
                PlayerThumbnailStyle.CANVAS,
                true,
                false,
                setOf("canvas"),
            ),
        )
        assertNull(
            selectAnimatedCoverUrl(
                "canvas",
                "apple",
                CanvasArtworkState.AVAILABLE,
                PlayerThumbnailStyle.CANVAS,
                true,
                false,
                setOf("canvas", "apple"),
            ),
        )
        assertEquals(
            "canvas",
            selectAnimatedCoverUrl("canvas", "apple", CanvasArtworkState.AVAILABLE, PlayerThumbnailStyle.CANVAS, true, false),
        )
    }

    @Test
    fun `Canvas is Canvas-only and animation gates every source`() {
        assertEquals(
            "canvas",
            selectAnimatedCoverUrl("canvas", "apple", CanvasArtworkState.AVAILABLE, PlayerThumbnailStyle.CANVAS, true, false),
        )
        assertEquals(
            "apple",
            selectAnimatedCoverUrl("canvas", "apple", CanvasArtworkState.AVAILABLE, PlayerThumbnailStyle.FULLSCREEN, true, false),
        )
        assertNull(
            selectAnimatedCoverUrl("canvas", "apple", CanvasArtworkState.AVAILABLE, PlayerThumbnailStyle.CANVAS, false, false),
        )
        assertNull(
            selectAnimatedCoverUrl("canvas", "apple", CanvasArtworkState.AVAILABLE, PlayerThumbnailStyle.CANVAS, true, true),
        )
    }
}
