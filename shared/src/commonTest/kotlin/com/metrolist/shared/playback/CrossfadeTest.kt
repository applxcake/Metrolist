package com.metrolist.shared.playback

import kotlin.math.nextDown
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CrossfadeTest {
    @Test
    fun currentPlayerKeepsOutgoingIdentityUntilHandoff() {
        assertEquals(10L, playbackInstanceIdForCurrentPlayer(11L, 10L))
        assertEquals(11L, playbackInstanceIdForCurrentPlayer(11L, null))
    }

    @Test
    fun progressFollowsMediaPositionAcrossPlaybackSpeeds() {
        assertEquals(0f, playbackCrossfadeProgress(175_000L, 180_000L, 175_000L))
        assertEquals(0.5f, playbackCrossfadeProgress(175_000L, 180_000L, 177_500L))
        assertEquals(1f, playbackCrossfadeProgress(175_000L, 180_000L, 180_000L))
    }

    @Test
    fun progressIsBoundedForLateAndInvalidWindows() {
        assertEquals(0f, playbackCrossfadeProgress(5_000L, 10_000L, 0L))
        assertEquals(1f, playbackCrossfadeProgress(5_000L, 10_000L, 15_000L))
        assertEquals(1f, playbackCrossfadeProgress(10_000L, 10_000L, 10_000L))
    }

    @Test
    fun crossfadeWaitsUntilTheIncomingPlayerIsRendering() {
        assertFalse(shouldStartPlaybackCrossfade(9_000L, 10_000L, 2_000L, incomingIsRendering = false))
        assertTrue(shouldStartPlaybackCrossfade(9_000L, 10_000L, 2_000L, incomingIsRendering = true))
        assertFalse(shouldStartPlaybackCrossfade(7_000L, 10_000L, 2_000L, incomingIsRendering = true))
        assertFalse(shouldStartPlaybackCrossfade(0L, 10_000L, 2_000L, incomingIsRendering = true))
    }

    @Test
    fun crossfadeDurationHonorsGaplessPreferenceAndBothTrackLengths() {
        assertEquals(0L, playbackCrossfadeDurationMs(true, true, true, 10_000L, 180_000L, 180_000L))
        assertEquals(0L, playbackCrossfadeDurationMs(false, false, false, 10_000L, 180_000L, 180_000L))
        assertEquals(4_000L, playbackCrossfadeDurationMs(true, false, true, 10_000L, 4_000L, 12_000L))
        assertEquals(15_000L, playbackCrossfadeDurationMs(true, false, false, 30_000L, 90_000L, 90_000L))
    }

    @Test
    fun gainsStaySmoothAndIncomingReachesFullVolumeOnlyAtTheEnd() {
        assertEquals(1f to 0f, playbackCrossfadeGains(0f))
        val midpoint = playbackCrossfadeGains(0.5f)
        assertTrue(midpoint.first in 0.7f..0.71f)
        assertTrue(midpoint.second in 0.7f..0.71f)
        assertTrue(playbackCrossfadeGains(1f.nextDown()).second < 1f)
        assertEquals(0f to 1f, playbackCrossfadeGains(1f))
    }

    @Test
    fun requestedVolumeSleepFadeAndCrossfadeComposeWithoutOverwritingEachOther() {
        assertEquals(0.2f, playbackOutputGain(requestedVolume = 0.5f, sleepTimerGain = 0.8f, transitionGain = 0.5f))
        assertEquals(0.4f, playbackOutputGain(requestedVolume = 1f, sleepTimerGain = 0.8f, transitionGain = 0.5f))
    }

    @Test
    fun normalizationIsOptionalAndAppliedExactlyOnce() {
        assertEquals(1f, playbackNormalizationGain(loudnessDb = -6.0, enabled = false))
        assertEquals(1f, playbackNormalizationGain(loudnessDb = null, enabled = true))

        val gain = playbackNormalizationGain(loudnessDb = -6.0, enabled = true)
        assertEquals(0.79810494f, playbackOutputGain(0.4f, 1f, 1f, gain), absoluteTolerance = 0.000001f)
        assertEquals(0.5f, playbackOutputGain(1f, 0.5f, 1f, gain))
    }
}
