package com.metrolist.shared.playback

import kotlin.test.Test
import kotlin.test.assertEquals

class LoadedPlaybackBufferTest {
    @Test
    fun durationDoesNotImplyLoadedMediaAndGapsStopBufferCoverage() {
        assertEquals(1_000L, loadedPlaybackBufferEndMs(1_000, 200_000, emptyList()))
        assertEquals(3_000L, loadedPlaybackBufferEndMs(1_000, 200_000, listOf(0L to 3_000L, 8_000L to 10_000L)))
        assertEquals(10_000L, loadedPlaybackBufferEndMs(1_000, 200_000, listOf(3_000L to 10_000L, 0L to 3_000L)))
        assertEquals(5_000L, loadedPlaybackBufferEndMs(1_000, 5_000, listOf(0L to 10_000L)))
        assertEquals(10_000L, loadedPlaybackBufferEndMs(1_000, 0, listOf(0L to 10_000L)))
    }
}
