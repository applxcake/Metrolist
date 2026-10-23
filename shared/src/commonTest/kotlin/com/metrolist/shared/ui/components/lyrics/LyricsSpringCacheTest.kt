package com.metrolist.shared.ui.components.lyrics

import kotlin.test.Test
import kotlin.test.assertNotSame
import kotlin.test.assertSame

class LyricsSpringCacheTest {
    @Test
    fun equivalentQuantizedParametersReuseTheSameSpring() {
        val spring = lyPlusSpringFor(20_000L, 0.8f)

        assertSame(spring, lyPlusSpringFor(20_004L, 0.801f))
        assertNotSame(spring, lyPlusSpringFor(20_010L, 0.8f))
        assertNotSame(spring, lyPlusSpringFor(20_000L, 0.9f))
    }

    @Test
    fun cacheEvictsTheLeastRecentlyUsedSpring() {
        val springs = (0 until 64).map { lyPlusSpringFor(30_000L + it * 20L) }

        assertSame(springs[0], lyPlusSpringFor(30_000L))
        lyPlusSpringFor(30_000L + 64 * 20L)

        assertSame(springs[0], lyPlusSpringFor(30_000L))
        assertNotSame(springs[1], lyPlusSpringFor(30_020L))
    }
}
