package com.metrolist.android.playback

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NextTrackPreloadTest {
    @Test
    fun nextTrackPreloadsAfterFiveSecondsOfPlayback() {
        assertFalse(shouldPreloadNextTrack(NEXT_TRACK_PRELOAD_DELAY_MS - 1L, "next"))
        assertTrue(shouldPreloadNextTrack(NEXT_TRACK_PRELOAD_DELAY_MS, "next"))
        assertFalse(shouldPreloadNextTrack(NEXT_TRACK_PRELOAD_DELAY_MS, null))
    }
}
