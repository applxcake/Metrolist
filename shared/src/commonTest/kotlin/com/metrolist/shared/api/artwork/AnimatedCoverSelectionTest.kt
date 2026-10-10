package com.metrolist.shared.api.artwork

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AnimatedCoverSelectionTest {
    @Test
    fun missingOrFailedAnimatedSourcesLeaveStaticArtworkInPlace() {
        for (state in CanvasArtworkState.entries) {
            assertNull(selectAnimatedCoverUrl(null, null, null, state, canvasEnabled = true, animatedCoversEnabled = true))
            assertNull(
                selectAnimatedCoverUrl(
                    "spotify",
                    "youtube",
                    "apple",
                    state,
                    canvasEnabled = true,
                    animatedCoversEnabled = true,
                    failedUrls = setOf("spotify", "youtube", "apple"),
                ),
            )
        }
    }

    @Test
    fun appleMusicRemainsCoverArtworkWhenCanvasModeSelectsIt() {
        val selected =
            selectAnimatedCoverUrl(
                canvasUrl = null,
                musicVideoUrl = null,
                animatedCoverUrl = "canvas-cache:///apple",
                canvasState = CanvasArtworkState.UNAVAILABLE,
                canvasEnabled = true,
                animatedCoversEnabled = true,
            )
        assertEquals("canvas-cache:///apple", selected)
        assertEquals(CanvasContentSource.APPLE_MUSIC, animatedArtworkSource(checkNotNull(selected), null, null))
        assertEquals(CanvasContentSource.SPOTIFY_CANVAS, animatedArtworkSource("spotify", "spotify", "youtube"))
        assertEquals(CanvasContentSource.YOUTUBE_MUSIC_VIDEO, animatedArtworkSource("youtube", "spotify", "youtube"))
    }

    @Test
    fun pendingPreferredSourcesDoNotFlashLowerPriorityArtwork() {
        val order = listOf(CanvasContentSource.SPOTIFY_CANVAS, CanvasContentSource.YOUTUBE_MUSIC_VIDEO, CanvasContentSource.APPLE_MUSIC)

        fun selected(
            pending: Set<CanvasContentSource>,
            enabled: Set<CanvasContentSource> = CanvasContentSource.entries.toSet(),
        ) = selectAnimatedCoverUrl(
            null,
            "youtube",
            "apple",
            CanvasArtworkState.LOADING,
            true,
            true,
            contentOrder = order,
            enabledSources = enabled,
            pendingSources = pending,
        )
        assertNull(selected(setOf(CanvasContentSource.SPOTIFY_CANVAS)))
        assertEquals("youtube", selected(emptySet()))
        assertEquals("youtube", selected(setOf(CanvasContentSource.SPOTIFY_CANVAS), setOf(CanvasContentSource.YOUTUBE_MUSIC_VIDEO)))
        assertEquals("youtube", selected(setOf(CanvasContentSource.APPLE_MUSIC)))
    }

    @Test
    fun hlsPlaylistsRequireSegmentCachingEvenWithQueryParameters() {
        assertTrue(isHlsArtworkUrl("https://mvod.itunes.apple.com/album/variant.m3u8?token=test"))
        assertTrue(isHlsArtworkUrl("https://mvod.itunes.apple.com/album/variant.M3U8"))
        assertFalse(isHlsArtworkUrl("https://canvaz.scdn.co/video.mp4?name=variant.m3u8"))
        assertFalse(isHlsArtworkUrl("canvas-cache:///song/format"))
    }

    @Test
    fun canvasSelectionRespectsSourceOrderAndUnavailableSpotifyState() {
        assertEquals(
            "youtube",
            selectAnimatedCoverUrl(
                canvasUrl = "spotify",
                musicVideoUrl = "youtube",
                animatedCoverUrl = "apple",
                canvasState = CanvasArtworkState.AVAILABLE,
                canvasEnabled = true,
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
                canvasEnabled = true,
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
                canvasEnabled = true,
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
                canvasEnabled = false,
                animatedCoversEnabled = true,
            ),
        )
        assertNull(
            selectAnimatedCoverUrl(
                canvasUrl = "spotify",
                musicVideoUrl = "youtube",
                animatedCoverUrl = "apple",
                canvasState = CanvasArtworkState.AVAILABLE,
                canvasEnabled = false,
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
                canvasEnabled = true,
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
                canvasEnabled = true,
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
                canvasEnabled = true,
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
                canvasEnabled = false,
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
