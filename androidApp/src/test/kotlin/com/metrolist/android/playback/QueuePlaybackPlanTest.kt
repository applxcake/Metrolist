package com.metrolist.android.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class QueuePlaybackPlanTest {
    @Test
    fun resolvedSeedDoesNotRotateLargeSourceQueue() {
        val source = (0 until 600).map { "song-$it" }

        val queue =
            buildQueueInSourceOrder(
                sourceItems = source,
                resolvedIndex = 317,
                resolvedItem = "resolved-song-317",
                placeholder = { "placeholder-$it" },
            )

        assertEquals(600, queue.size)
        assertEquals("placeholder-song-0", queue.first())
        assertEquals("resolved-song-317", queue[317])
        assertEquals("placeholder-song-599", queue.last())
    }
}
