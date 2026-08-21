package com.metrolist.android.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackMediaUriTest {
    @Test
    fun resolvedResourceUriIsNotAQueuePlaceholder() {
        assertFalse(isUnresolvedPlaybackUri("metrolist://resource/resource-1"))
        assertTrue(isUnresolvedPlaybackUri("metrolist://song-id/1"))
        assertFalse(isUnresolvedPlaybackUri("https://example.com/audio"))
    }

    @Test
    fun boundResourcesHaveDistinctMediaSourceIdentities() {
        val first = playbackMediaUri("resource-1", hasVideo = true, videoItag = 160)
        val second = playbackMediaUri("resource-2", hasVideo = true, videoItag = 160)

        assertEquals("metrolist://resource/resource-1?video=1&itag=160", first)
        assertNotEquals(first, second)
        assertEquals("resource-1", playbackResourceKey(first))
    }

    @Test
    fun videoQualityChangeHasDistinctMediaSourceIdentity() {
        val lowQuality = playbackMediaUri("resource-1", hasVideo = true, videoItag = 160)
        val highQuality = playbackMediaUri("resource-2", hasVideo = true, videoItag = 248)

        assertNotEquals(lowQuality, highQuality)
    }

    @Test
    fun placeholdersAreNotResourceBindings() {
        assertNull(playbackResourceKey("metrolist://video-id"))
        assertNull(playbackResourceKey("file:///music/video.mp4"))
        assertNull(playbackResourceKey("metrolist://resource/resource-1/extra"))
        assertNull(playbackResourceKey("https://resource/resource-1"))
    }

    @Test
    fun mediaItemRefreshUsesExactBoundResource() {
        assertFalse(
            playbackMediaItemNeedsRefresh(
                currentUri = "metrolist://resource/resource-1?video=1&itag=160",
                resourceKey = "resource-1",
                hasVideo = true,
                videoItag = 160,
            ),
        )
        assertTrue(
            playbackMediaItemNeedsRefresh(
                currentUri = "metrolist://resource/resource-1?video=1&itag=160",
                resourceKey = "resource-2",
                hasVideo = true,
                videoItag = 160,
            ),
        )
    }

    @Test
    fun audioFallbackRequiresOneVideoAttempt() {
        val beforeAttempt =
            playbackMediaItemIsReady(
                currentUri = "metrolist://resource/resource-1",
                resourceKey = "resource-1",
                resourceHasVideo = false,
                songRequiresVideo = true,
                videoFallbackAccepted = false,
            )
        val afterAttempt =
            playbackMediaItemIsReady(
                currentUri = "metrolist://resource/resource-1",
                resourceKey = "resource-1",
                resourceHasVideo = false,
                songRequiresVideo = true,
                videoFallbackAccepted = true,
            )

        assertFalse(beforeAttempt)
        assertTrue(afterAttempt)
    }
}
