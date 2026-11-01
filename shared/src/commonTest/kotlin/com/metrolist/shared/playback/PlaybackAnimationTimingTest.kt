package com.metrolist.shared.playback

import com.metrolist.shared.api.lyrics.LyricsUtils.lyricsPositionForOffset
import com.metrolist.shared.ui.components.lyrics.advanceSmoothPlaybackPosition
import com.metrolist.shared.ui.components.lyrics.correctSmoothEstimate
import com.metrolist.shared.ui.components.lyrics.isPlaybackPositionDiscontinuity
import com.metrolist.shared.ui.components.playbackAnimationDelayMillis
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlaybackAnimationTimingTest {
    @Test
    fun independentAnimationClocksCoalesceWithoutBusyLoopingAtBoundaries() {
        val wakeTimes = listOf(1L, 7L, 15L).map { now -> now + playbackAnimationDelayMillis(now, 16L) }
        assertEquals(listOf(16L, 16L, 16L), wakeTimes)
        assertEquals(16L, playbackAnimationDelayMillis(16L, 16L))
        assertEquals(1L, playbackAnimationDelayMillis(31L, 16L))
        assertEquals(0L, playbackAnimationDelayMillis(7L, 0L))
    }

    @Test
    fun smoothPlaybackPositionUsesSpeedAndStaysBounded() {
        assertEquals(1250.0, advanceSmoothPlaybackPosition(1000.0, 100L, 2.5f, 5000L))
        assertEquals(5000.0, advanceSmoothPlaybackPosition(4990.0, 100L, 1f, 5000L))
        assertEquals(2000.0, advanceSmoothPlaybackPosition(1000.0, 1000L, 1f, 5000L))
    }

    @Test
    fun smoothEstimateSnapsOnPersistentDrift() {
        assertEquals(1200.0, correctSmoothEstimate(1000.0, 1200L, 5000L, 0L, 1f))
        assertEquals(1200.0, correctSmoothEstimate(1200.0, 1000L, 5000L, 0L, 1f))
        assertEquals(1000.0, correctSmoothEstimate(1500.0, 1000L, 5000L, 0L, 1f))
        val partial = correctSmoothEstimate(1000.0, 1100L, 5000L, 0L, 1f)
        assertTrue(partial > 1000.0 && partial < 1100.0)
        assertEquals(0.0, correctSmoothEstimate(-50.0, -100L, 5000L, 0L, 1f))
        assertEquals(5000.0, correctSmoothEstimate(4900.0, 6000L, 5000L, 0L, 1f))
    }

    @Test
    fun delayedSampleCorrectionDoesNotPullTheClockBackwards() {
        for (speed in listOf(0.5f, 1f, 2f)) {
            for (sampleAge in listOf(16L, 32L, 100L, 750L)) {
                val nowPosition = 1000.0 + sampleAge * speed
                assertEquals(nowPosition, correctSmoothEstimate(nowPosition, 1000L, 5000L, sampleAge, speed))
            }
        }
        assertEquals(5000.0, correctSmoothEstimate(5000.0, 4990L, 5000L, 100L, 2f))
        assertEquals(1000.0, correctSmoothEstimate(1000.0, 1000L, 5000L, -10L, 1f))
    }

    @Test
    fun zeroOffsetWordBoundaryIsReachedBetweenPositionPolls() {
        // The supplied LYPRIO payload starts its first word at 447 ms, between 400/500 ms polls.
        val beforeStart = advanceSmoothPlaybackPosition(400.0, 46L, 1f, 5000L)
        val atStart = advanceSmoothPlaybackPosition(400.0, 47L, 1f, 5000L)
        assertEquals(446L, lyricsPositionForOffset(beforeStart.toLong(), 0))
        assertEquals(447L, lyricsPositionForOffset(atStart.toLong(), 0))
        assertEquals(atStart, correctSmoothEstimate(atStart, 400L, 5000L, 47L, 1f))
    }

    @Test
    fun positionClockRebasesAfterSeekButAcceptsBackgroundSampling() {
        assertTrue(isPlaybackPositionDiscontinuity(10_000L, 30_000L, 100L, 1f))
        assertTrue(isPlaybackPositionDiscontinuity(30_000L, 10_000L, 100L, 1f))
        assertTrue(isPlaybackPositionDiscontinuity(10_000L, 9_950L, 16L, 1f))
        assertEquals(false, isPlaybackPositionDiscontinuity(10_000L, 11_000L, 1_000L, 1f))
        assertEquals(false, isPlaybackPositionDiscontinuity(10_000L, 10_750L, 1_000L, 0.75f))
    }
}
