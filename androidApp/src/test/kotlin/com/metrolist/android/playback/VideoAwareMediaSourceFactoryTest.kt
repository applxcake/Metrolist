package com.metrolist.android.playback

import com.metrolist.shared.youtube.playback.PlaybackResource
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoAwareMediaSourceFactoryTest {
    @Test
    fun mergesSeparateAudioAndVideoStreams() {
        assertTrue(shouldMergeSeparateVideoStream(resource(videoUrl = "https://example.test/video")))
    }

    @Test
    fun doesNotMergeAdaptiveManifestWithItself() {
        val manifestUrl = "https://example.test/manifest.m3u8"

        assertFalse(shouldMergeSeparateVideoStream(resource(url = manifestUrl, videoUrl = manifestUrl)))
    }

    @Test
    fun doesNotMergeAudioOnlyStream() {
        assertFalse(shouldMergeSeparateVideoStream(resource()))
    }

    @Test
    fun cachesVideoWhenActiveCacheConfigurationMatchesSettings() {
        assertTrue(shouldCacheVideoRequest("metrolistvideo", configuredCacheLimitMb = 512, currentCacheLimitMb = 512))
        assertTrue(shouldCacheVideoRequest("metrolistvideo", configuredCacheLimitMb = -1, currentCacheLimitMb = -1))
    }

    @Test
    fun doesNotCacheVideoAfterRuntimeCacheSettingChange() {
        assertFalse(shouldCacheVideoRequest("metrolistvideo", configuredCacheLimitMb = 0, currentCacheLimitMb = 512))
        assertFalse(shouldCacheVideoRequest("metrolistvideo", configuredCacheLimitMb = -1, currentCacheLimitMb = 512))
        assertFalse(shouldCacheVideoRequest("metrolistvideo", configuredCacheLimitMb = 1024, currentCacheLimitMb = 512))
    }

    @Test
    fun doesNotRouteAudioThroughVideoWriteCache() {
        assertFalse(shouldCacheVideoRequest("metrolist", configuredCacheLimitMb = 512, currentCacheLimitMb = 512))
    }

    @Test
    fun recognizesOnlyUnresolvedQueueUris() {
        assertTrue(isUnresolvedPlaybackUri("metrolist"))
        assertFalse(isUnresolvedPlaybackUri("metrolistvideo"))
        assertFalse(isUnresolvedPlaybackUri("https"))
        assertFalse(isUnresolvedPlaybackUri(null))
    }

    private fun resource(
        url: String = "https://example.test/audio",
        videoUrl: String? = null,
    ) = PlaybackResource(
        videoId = "video-id",
        url = url,
        headers = emptyMap(),
        loudnessDb = null,
        expiresAt = null,
        videoUrl = videoUrl,
    )
}
