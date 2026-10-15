package com.metrolist.shared.ui.player

import kotlin.test.Test
import kotlin.test.assertEquals

class ProgressiveSeekTest {
    @Test
    fun firstSeekUsesSingleStep() {
        assertEquals(1, nextSeekMultiplier(previousMultiplier = 1, elapsedMs = Long.MAX_VALUE))
    }

    @Test
    fun rapidSeekGrowsTheMultiplier() {
        assertEquals(2, nextSeekMultiplier(previousMultiplier = 1, elapsedMs = 500))
        assertEquals(3, nextSeekMultiplier(previousMultiplier = 2, elapsedMs = 0))
    }

    @Test
    fun spacedSeekResetsTheMultiplier() {
        assertEquals(1, nextSeekMultiplier(previousMultiplier = 4, elapsedMs = 1_000))
        assertEquals(1, nextSeekMultiplier(previousMultiplier = 4, elapsedMs = 5_000))
    }
}
