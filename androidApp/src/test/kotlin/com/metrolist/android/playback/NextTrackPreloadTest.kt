package com.metrolist.android.playback

import androidx.media3.common.Player
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NextTrackPreloadTest {
    @Test
    fun repeatModeSelectsTheExpectedQueueItem() {
        assertTrue(repeatedQueueIndex(Player.REPEAT_MODE_ONE, currentIndex = 1, lastIndex = 2) == 1)
        assertTrue(repeatedQueueIndex(Player.REPEAT_MODE_ALL, currentIndex = 2, lastIndex = 2) == 0)
        assertTrue(repeatedQueueIndex(Player.REPEAT_MODE_ALL, currentIndex = 1, lastIndex = 2) == null)
        assertTrue(repeatedQueueIndex(Player.REPEAT_MODE_OFF, currentIndex = 2, lastIndex = 2) == null)
    }

    @Test
    fun nextTrackPreloadsAfterFiveSecondsOfPlayback() {
        assertFalse(shouldPreloadNextTrack(NEXT_TRACK_PRELOAD_DELAY_MS - 1L, "next", Player.REPEAT_MODE_OFF))
        assertTrue(shouldPreloadNextTrack(NEXT_TRACK_PRELOAD_DELAY_MS, "next", Player.REPEAT_MODE_OFF))
        assertFalse(shouldPreloadNextTrack(NEXT_TRACK_PRELOAD_DELAY_MS, null, Player.REPEAT_MODE_OFF))
        assertFalse(shouldPreloadNextTrack(NEXT_TRACK_PRELOAD_DELAY_MS, "next", Player.REPEAT_MODE_ONE))
    }
}
