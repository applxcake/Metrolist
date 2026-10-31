package com.metrolist.android.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CanvasFrameSamplerTest {
    @Test
    fun samplesImmediatelyThenAtMostTwicePerSecond() {
        val sampler = CanvasFrameSampler()
        assertEquals(36 to 64, sampler.sampleSize(0, 1080, 1920))
        for (time in 1L until 500L) {
            assertNull(sampler.sampleSize(time, 1080, 1920))
        }
        assertEquals(36 to 64, sampler.sampleSize(500, 1080, 1920))
        assertNull(sampler.sampleSize(999, 1080, 1920))
        assertEquals(36 to 64, sampler.sampleSize(1000, 1080, 1920))
    }

    @Test
    fun boundsCopiesWithoutStretchingOrUpscalingFrames() {
        val dimensions =
            listOf(
                (1920 to 1080) to (64 to 36),
                (1080 to 1920) to (36 to 64),
                (1080 to 1080) to (64 to 64),
                (16 to 32) to (16 to 32),
                (Int.MAX_VALUE to 1) to (64 to 1),
                (1 to Int.MAX_VALUE) to (1 to 64),
            )
        dimensions.forEach { (input, expected) ->
            assertEquals(expected, CanvasFrameSampler().sampleSize(0, input.first, input.second))
        }
    }

    @Test
    fun invalidSurfacesDoNotDelayTheFirstUsableFrame() {
        val sampler = CanvasFrameSampler()
        assertNull(sampler.sampleSize(0, 0, 1920))
        assertNull(sampler.sampleSize(0, 1080, 0))
        assertNull(sampler.sampleSize(0, -1, 1920))
        assertEquals(36 to 64, sampler.sampleSize(0, 1080, 1920))
    }

    @Test
    fun surfaceOrSourceResetAllowsAnImmediateReplacementSample() {
        val sampler = CanvasFrameSampler()
        assertEquals(36 to 64, sampler.sampleSize(0, 1080, 1920))
        sampler.reset()
        assertEquals(64 to 36, sampler.sampleSize(1, 1920, 1080))
        assertNull(sampler.sampleSize(500, 1920, 1080))
        assertEquals(64 to 36, sampler.sampleSize(501, 1920, 1080))
    }
}
