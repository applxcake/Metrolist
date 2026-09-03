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
    fun disabledMusicVideosRequestAudioForVideoSongs() {
        assertFalse(shouldRequestQueueVideo(musicVideosEnabled = false, isVideoSong = true))
        assertTrue(shouldRequestQueueVideo(musicVideosEnabled = true, isVideoSong = true))
        assertFalse(shouldRequestQueueVideo(musicVideosEnabled = true, isVideoSong = false))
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
    fun warmedReplacementRetargetsOnlyAfterPlaybackJumps() {
        assertTrue(shouldRetargetWarmedReplacement(7_999L, 10_000L))
        assertTrue(shouldRetargetWarmedReplacement(12_001L, 10_000L))
        assertFalse(shouldRetargetWarmedReplacement(11_999L, 10_000L))
        assertFalse(shouldRetargetWarmedReplacement(30_000L, 30_000L))
    }

    @Test
    fun videoReplacementPreloadsBeforeItsSurfaceIsTransferred() {
        assertTrue(
            shouldEnableVideoTrackForPreparation(
                hasVideo = true,
                preparingReplacement = true,
                hasSurface = false,
            ),
        )
        assertTrue(
            shouldEnableVideoTrackForPreparation(
                hasVideo = true,
                preparingReplacement = false,
                hasSurface = true,
            ),
        )
        assertFalse(
            shouldEnableVideoTrackForPreparation(
                hasVideo = true,
                preparingReplacement = false,
                hasSurface = false,
            ),
        )
        assertFalse(
            shouldEnableVideoTrackForPreparation(
                hasVideo = false,
                preparingReplacement = true,
                hasSurface = true,
            ),
        )
    }
}
