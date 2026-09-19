package com.metrolist.shared.api.artwork

import com.metrolist.shared.settings.PlayerThumbnailStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AnimatedCoverSelectionTest {
    @Test
    fun `Canvas uses available fallbacks while Spotify loads`() {
        assertEquals(
            "mv",
            selectAnimatedCoverUrl(
                canvasUrl = null,
                musicVideoUrl = "mv",
                animatedCoverUrl = "apple",
                canvasState = CanvasArtworkState.LOADING,
                thumbnailStyle = PlayerThumbnailStyle.CANVAS,
                animatedCoversEnabled = true,
                reduceVisualEffects = false,
            ),
        )
        assertEquals(
            "mv",
            selectAnimatedCoverUrl(null, "mv", "apple", CanvasArtworkState.UNAVAILABLE, PlayerThumbnailStyle.CANVAS, true, false),
        )
        assertNull(
            selectAnimatedCoverUrl(null, null, null, CanvasArtworkState.UNAVAILABLE, PlayerThumbnailStyle.CANVAS, true, false),
        )
    }

    @Test
    fun `playback failures advance through each source and reset for a new track`() {
        assertEquals(
            "mv",
            selectAnimatedCoverUrl(
                "canvas",
                "mv",
                "apple",
                CanvasArtworkState.AVAILABLE,
                PlayerThumbnailStyle.CANVAS,
                true,
                false,
                setOf("canvas"),
            ),
        )
        assertEquals(
            "apple",
            selectAnimatedCoverUrl(
                "canvas",
                "mv",
                "apple",
                CanvasArtworkState.AVAILABLE,
                PlayerThumbnailStyle.CANVAS,
                true,
                false,
                setOf("canvas", "mv"),
            ),
        )
        assertNull(
            selectAnimatedCoverUrl(
                "canvas",
                "mv",
                "apple",
                CanvasArtworkState.AVAILABLE,
                PlayerThumbnailStyle.CANVAS,
                true,
                false,
                setOf("canvas", "mv", "apple"),
            ),
        )
        assertEquals(
            "mv",
            selectAnimatedCoverUrl("canvas", "mv", "apple", CanvasArtworkState.AVAILABLE, PlayerThumbnailStyle.CANVAS, true, false),
        )
    }

    @Test
    fun `Canvas is Canvas-only and animation gates every source`() {
        assertEquals(
            "mv",
            selectAnimatedCoverUrl("canvas", "mv", "apple", CanvasArtworkState.AVAILABLE, PlayerThumbnailStyle.CANVAS, true, false),
        )
        assertEquals(
            "apple",
            selectAnimatedCoverUrl("canvas", "mv", "apple", CanvasArtworkState.AVAILABLE, PlayerThumbnailStyle.FULLSCREEN, true, false),
        )
        assertNull(
            selectAnimatedCoverUrl("canvas", "mv", "apple", CanvasArtworkState.AVAILABLE, PlayerThumbnailStyle.CANVAS, false, false),
        )
        assertNull(
            selectAnimatedCoverUrl("canvas", "mv", "apple", CanvasArtworkState.AVAILABLE, PlayerThumbnailStyle.CANVAS, true, true),
        )
    }

    @Test
    fun `Spotify URL is ignored until available`() {
        CanvasArtworkState.entries.filter { it != CanvasArtworkState.AVAILABLE }.forEach { state ->
            assertEquals(
                "apple",
                selectAnimatedCoverUrl(
                    "canvas",
                    "mv",
                    "apple",
                    state,
                    PlayerThumbnailStyle.CANVAS,
                    true,
                    false,
                    setOf("mv"),
                ),
            )
        }
    }

    @Test
    fun `default Canvas order prefers YouTube then Spotify then Apple Music`() {
        assertEquals(
            listOf(
                CanvasContentSource.YOUTUBE_MUSIC_VIDEO,
                CanvasContentSource.SPOTIFY_CANVAS,
                CanvasContentSource.APPLE_MUSIC,
            ),
            CanvasContentSource.parseOrder(""),
        )
    }

    @Test
    fun `custom Canvas order is respected`() {
        val order =
            listOf(
                CanvasContentSource.APPLE_MUSIC,
                CanvasContentSource.YOUTUBE_MUSIC_VIDEO,
                CanvasContentSource.SPOTIFY_CANVAS,
            )
        assertEquals(
            "apple",
            selectAnimatedCoverUrl(
                "canvas",
                "mv",
                "apple",
                CanvasArtworkState.AVAILABLE,
                PlayerThumbnailStyle.CANVAS,
                true,
                false,
                contentOrder = order,
            ),
        )
        assertEquals(
            order,
            CanvasContentSource.parseOrder(CanvasContentSource.serialize(order)),
        )
    }
}
