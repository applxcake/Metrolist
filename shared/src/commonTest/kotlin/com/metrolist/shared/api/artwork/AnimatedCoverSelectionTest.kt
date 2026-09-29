package com.metrolist.shared.api.artwork

import com.metrolist.shared.settings.PlayerThumbnailStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AnimatedCoverSelectionTest {
    @Test
    fun canvasSelectionRespectsSourceOrderAndUnavailableSpotifyState() {
        assertEquals(
            "youtube",
            selectAnimatedCoverUrl(
                canvasUrl = "spotify",
                musicVideoUrl = "youtube",
                animatedCoverUrl = "apple",
                canvasState = CanvasArtworkState.AVAILABLE,
                thumbnailStyle = PlayerThumbnailStyle.CANVAS,
                animatedCoversEnabled = true,
            ),
        )
        assertEquals(
            "spotify",
            selectAnimatedCoverUrl(
                canvasUrl = "spotify",
                musicVideoUrl = "youtube",
                animatedCoverUrl = "apple",
                canvasState = CanvasArtworkState.AVAILABLE,
                thumbnailStyle = PlayerThumbnailStyle.CANVAS,
                animatedCoversEnabled = true,
                failedUrls = setOf("youtube"),
                contentOrder =
                    listOf(
                        CanvasContentSource.SPOTIFY_CANVAS,
                        CanvasContentSource.YOUTUBE_MUSIC_VIDEO,
                        CanvasContentSource.APPLE_MUSIC,
                    ),
            ),
        )
        assertEquals(
            "apple",
            selectAnimatedCoverUrl(
                canvasUrl = "spotify",
                musicVideoUrl = null,
                animatedCoverUrl = "apple",
                canvasState = CanvasArtworkState.NOT_REQUESTED,
                thumbnailStyle = PlayerThumbnailStyle.CANVAS,
                animatedCoversEnabled = true,
            ),
        )
    }

    @Test
    fun nonCanvasPlayerUsesAppleCoverAndFailuresFallBackToStaticArtwork() {
        assertEquals(
            "apple",
            selectAnimatedCoverUrl(
                canvasUrl = "spotify",
                musicVideoUrl = "youtube",
                animatedCoverUrl = "apple",
                canvasState = CanvasArtworkState.AVAILABLE,
                thumbnailStyle = PlayerThumbnailStyle.FULLSCREEN,
                animatedCoversEnabled = true,
            ),
        )
        assertNull(
            selectAnimatedCoverUrl(
                canvasUrl = "spotify",
                musicVideoUrl = "youtube",
                animatedCoverUrl = "apple",
                canvasState = CanvasArtworkState.AVAILABLE,
                thumbnailStyle = PlayerThumbnailStyle.FULLSCREEN,
                animatedCoversEnabled = true,
                failedUrls = setOf("apple"),
            ),
        )
        assertNull(
            selectAnimatedCoverUrl(
                canvasUrl = null,
                musicVideoUrl = "youtube",
                animatedCoverUrl = "apple",
                canvasState = CanvasArtworkState.AVAILABLE,
                thumbnailStyle = PlayerThumbnailStyle.CANVAS,
                animatedCoversEnabled = false,
            ),
        )
    }

    @Test
    fun artworkSourceSwitchesPreserveOrderAndAllowDisablingEverySource() {
        val enabled = CanvasContentSource.parseEnabled("APPLE_MUSIC,SPOTIFY_CANVAS")
        assertEquals(CanvasContentSource.entries.toSet(), CanvasContentSource.parseEnabled(""))
        assertEquals(emptySet(), CanvasContentSource.parseEnabled("NONE"))
        assertEquals(setOf(CanvasContentSource.APPLE_MUSIC, CanvasContentSource.SPOTIFY_CANVAS), enabled)
        assertEquals(
            "spotify",
            selectAnimatedCoverUrl(
                canvasUrl = "spotify",
                musicVideoUrl = "youtube",
                animatedCoverUrl = "apple",
                canvasState = CanvasArtworkState.AVAILABLE,
                thumbnailStyle = PlayerThumbnailStyle.CANVAS,
                animatedCoversEnabled = true,
                enabledSources = enabled,
            ),
        )
        assertNull(
            selectAnimatedCoverUrl(
                canvasUrl = "spotify",
                musicVideoUrl = "youtube",
                animatedCoverUrl = "apple",
                canvasState = CanvasArtworkState.AVAILABLE,
                thumbnailStyle = PlayerThumbnailStyle.CANVAS,
                animatedCoversEnabled = true,
                enabledSources = emptySet(),
            ),
        )
        assertNull(
            selectAnimatedCoverUrl(
                canvasUrl = null,
                musicVideoUrl = null,
                animatedCoverUrl = "apple",
                canvasState = CanvasArtworkState.NOT_REQUESTED,
                thumbnailStyle = PlayerThumbnailStyle.COMPACT,
                animatedCoversEnabled = true,
                enabledSources = setOf(CanvasContentSource.SPOTIFY_CANVAS),
            ),
        )
    }

    @Test
    fun canvasSourceOrderRoundTripsAndFillsMissingSources() {
        assertEquals(
            listOf(CanvasContentSource.SPOTIFY_CANVAS, CanvasContentSource.YOUTUBE_MUSIC_VIDEO, CanvasContentSource.APPLE_MUSIC),
            CanvasContentSource.parseOrder("SPOTIFY_CANVAS,SPOTIFY_CANVAS"),
        )
        assertEquals(
            "APPLE_MUSIC,YOUTUBE_MUSIC_VIDEO",
            CanvasContentSource.serialize(listOf(CanvasContentSource.APPLE_MUSIC, CanvasContentSource.YOUTUBE_MUSIC_VIDEO)),
        )
    }
}
