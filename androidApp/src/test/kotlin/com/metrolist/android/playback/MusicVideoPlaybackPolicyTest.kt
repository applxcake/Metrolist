package com.metrolist.android.playback

import com.metrolist.shared.settings.MusicVideoQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicVideoPlaybackPolicyTest {
    @Test
    fun previousRestartsAfterFiveSecondsOrAtStartOfQueue() {
        assertFalse(shouldRestartCurrentItem(playbackPositionMs = 4_999L, currentQueueIndex = 1))
        assertTrue(shouldRestartCurrentItem(playbackPositionMs = 5_000L, currentQueueIndex = 1))
        assertTrue(shouldRestartCurrentItem(playbackPositionMs = 0L, currentQueueIndex = 0))
    }

    @Test
    fun availabilityAndAutomaticActivationAreIndependent() {
        assertFalse(shouldRequestQueueVideo(musicVideosEnabled = false, autoPlayMusicVideos = true, isVideoSong = true))
        assertTrue(shouldRequestQueueVideo(musicVideosEnabled = true, autoPlayMusicVideos = true, isVideoSong = true))
        assertFalse(shouldRequestQueueVideo(musicVideosEnabled = true, autoPlayMusicVideos = false, isVideoSong = true))
        assertFalse(shouldRequestQueueVideo(musicVideosEnabled = true, autoPlayMusicVideos = true, isVideoSong = false))
    }

    @Test
    fun manualSelectionEnablesAnInitiallyAudioOnlyVideoSong() {
        val automaticVideo =
            shouldRequestQueueVideo(
                musicVideosEnabled = true,
                autoPlayMusicVideos = false,
                isVideoSong = true,
            )
        val manualVideo = manualVideoModeTarget(isVideoModeActive = automaticVideo)

        assertFalse(automaticVideo)
        assertTrue(manualVideo)
        assertFalse(shouldResolveMusicTrackCounterpart(sourceIsVideoSong = true, wantVideo = manualVideo))
    }

    @Test
    fun audioModeActiveSuppressesVideoEvenForVideoSongs() {
        assertFalse(
            shouldRequestQueueVideo(
                musicVideosEnabled = true,
                autoPlayMusicVideos = true,
                isVideoSong = true,
                isVideoModeActive = false,
            ),
        )
    }

    @Test
    fun videoModeActiveRequestsVideoForStandardSongs() {
        assertTrue(
            shouldRequestQueueVideo(
                musicVideosEnabled = true,
                autoPlayMusicVideos = false,
                isVideoSong = false,
                isVideoModeActive = true,
            ),
        )
        assertTrue(
            shouldRequestQueueVideo(
                musicVideosEnabled = false,
                autoPlayMusicVideos = false,
                isVideoSong = false,
                isVideoModeActive = true,
            ),
        )
        assertFalse(
            shouldRequestQueueVideo(
                musicVideosEnabled = true,
                autoPlayMusicVideos = false,
                isVideoSong = false,
                isVideoModeActive = true,
                isLocal = true,
            ),
        )
        assertFalse(
            shouldRequestQueueVideo(
                musicVideosEnabled = true,
                autoPlayMusicVideos = false,
                isVideoSong = false,
                isVideoModeActive = true,
                isPodcast = true,
            ),
        )
    }

    @Test
    fun queueVideoModeRequiresResolvedVideoStream() {
        assertTrue(shouldActivateQueueVideoMode(videoRequested = true, resolvedResourceHasVideo = true))
        assertFalse(shouldActivateQueueVideoMode(videoRequested = true, resolvedResourceHasVideo = false))
        assertFalse(shouldActivateQueueVideoMode(videoRequested = false, resolvedResourceHasVideo = true))
    }

    @Test
    fun automaticQualityIsCappedWhileExplicitQualityIsPreserved() {
        assertEquals(720, androidVideoMaxHeight(MusicVideoQuality.AUTO, 1080))
        assertEquals(480, androidVideoMaxHeight(MusicVideoQuality.AUTO, 480))
        assertEquals(1080, androidVideoMaxHeight(MusicVideoQuality.P1080, 1080))
    }

    @Test
    fun warmedReplacementCatchesUpWithCurrentPlayback() {
        assertEquals(
            14_500L,
            catchUpPlaybackPosition(
                requestedPositionMs = 12_000L,
                sourcePositionAtPrepareMs = 8_000L,
                sourcePositionNowMs = 10_500L,
            ),
        )
        assertEquals(0L, catchUpPlaybackPosition(1_000L, 10_000L, 0L))
    }

    @Test
    fun warmedReplacementAlignsItsActualClockBeforeHandoff() {
        assertTrue(shouldRetargetWarmedReplacement(7_999L, 10_000L, isPlaying = true))
        assertTrue(shouldRetargetWarmedReplacement(12_001L, 10_000L, isPlaying = true))
        assertFalse(shouldRetargetWarmedReplacement(10_100L, 10_000L, isPlaying = true))
        assertTrue(shouldRetargetWarmedReplacement(10_101L, 10_000L, isPlaying = true))
        assertTrue(shouldRetargetWarmedReplacement(10_001L, 10_000L, isPlaying = false))
        assertFalse(shouldRetargetWarmedReplacement(30_000L, 30_000L, isPlaying = false))
    }

    @Test
    fun videoReplacementKeepsItsTrackWarmUntilHandoff() {
        assertTrue(
            shouldEnableVideoTrack(
                hasVideo = true,
                preserveWarmTrack = true,
                hasSurface = false,
            ),
        )
        assertFalse(
            shouldEnableVideoTrack(
                hasVideo = false,
                preserveWarmTrack = true,
                hasSurface = true,
            ),
        )
    }

    @Test
    fun videoReplacementDisablesItsTrackWhenSurfaceWasClearedDuringWarmup() {
        assertFalse(
            shouldEnableVideoTrackAfterWarmup(
                hasVideo = true,
                hasSurface = false,
                surfaceRevisionAtPrepare = 1L,
                surfaceRevisionAtHandoff = 2L,
            ),
        )
        assertTrue(
            shouldEnableVideoTrackAfterWarmup(
                hasVideo = true,
                hasSurface = false,
                surfaceRevisionAtPrepare = 1L,
                surfaceRevisionAtHandoff = 1L,
            ),
        )
        assertTrue(
            shouldEnableVideoTrackAfterWarmup(
                hasVideo = true,
                hasSurface = true,
                surfaceRevisionAtPrepare = 1L,
                surfaceRevisionAtHandoff = 2L,
            ),
        )
    }
}
