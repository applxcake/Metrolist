package com.metrolist.android.playback

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Test

class ExoMusicPlayerVolumeTest {
    @Test
    fun equalPowerEnvelopeKeepsConstantPowerAtMidpoint() {
        val outgoing = equalPowerOutgoingGain(0.5f)
        val incoming = equalPowerIncomingGain(0.5f)

        assertEquals(0.7071f, outgoing, 0.0001f)
        assertEquals(0.7071f, incoming, 0.0001f)
        assertEquals(1f, outgoing * outgoing + incoming * incoming, 0.0001f)
    }

    @Test
    fun crossfadeTimingUsesWallClockDurationAtChangedPlaybackSpeed() {
        assertEquals(20_000L, crossfadeMediaDurationMs(wallClockDurationMs = 10_000L, playbackSpeed = 2f))
        assertEquals(5_000L, crossfadeMediaDurationMs(wallClockDurationMs = 10_000L, playbackSpeed = 0.5f))
    }

    @Test
    fun mediaProgressCanAccelerateEnvelopeAfterPlaybackSpeedChange() {
        assertEquals(
            0.6f,
            crossfadeProgress(wallClockProgress = 0.25f, outgoingMediaProgress = 0.6f),
            0.0001f,
        )
    }

    @Test
    fun resolvingLaterQueueItemDoesNotTouchActiveCrossfadePair() {
        assertEquals(false, crossfadeQueueMutationTouchesActivePair(mutationIndex = 2, incomingIndex = 1))
    }

    @Test
    fun replacingIncomingQueueItemTouchesActiveCrossfadePair() {
        assertEquals(true, crossfadeQueueMutationTouchesActivePair(mutationIndex = 1, incomingIndex = 1))
    }

    @Test
    fun bufferingIncomingPlayerIsNotReadyEvenIfIsPlayingWasTransientlyTrue() {
        assertEquals(
            false,
            isCrossfadeIncomingReady(
                playbackState = Player.STATE_BUFFERING,
                isPlaying = true,
                currentIndex = 1,
                expectedIndex = 1,
            ),
        )
    }

    @Test
    fun readyIncomingPlayerAtExpectedIndexCanStartFade() {
        assertEquals(
            true,
            isCrossfadeIncomingReady(
                playbackState = Player.STATE_READY,
                isPlaying = true,
                currentIndex = 1,
                expectedIndex = 1,
            ),
        )
    }

    @Test
    fun crossfadeEnvelopeAppliesAfterNormalizedBaseIsClamped() {
        assertEquals(
            0.25f,
            calculateCrossfadeVolume(
                requestedVolume = 1f,
                normalizationGain = 3f,
                sleepTimerGain = 1f,
                crossfadeFactor = 0.25f,
            ),
            0.0001f,
        )
    }

    @Test
    fun bothEnvelopesRemainEffectiveWithNormalizationBoost() {
        assertEquals(
            0.25f,
            calculateCrossfadeVolume(
                requestedVolume = 1f,
                normalizationGain = 2f,
                sleepTimerGain = 0.5f,
                crossfadeFactor = 0.5f,
            ),
            0.0001f,
        )
    }

}
