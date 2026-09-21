package com.metrolist.shared.playback

import com.metrolist.shared.ui.components.lyrics.advanceSmoothPlaybackPosition
import com.metrolist.shared.ui.components.playbackAnimationDelayMillis
import kotlin.test.Test
import kotlin.test.assertEquals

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
        assertEquals(1100.0, advanceSmoothPlaybackPosition(1000.0, 1000L, 1f, 5000L))
    }
}
