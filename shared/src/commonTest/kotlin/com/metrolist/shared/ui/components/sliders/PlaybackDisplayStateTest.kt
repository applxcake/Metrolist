package com.metrolist.shared.ui.components.sliders

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlaybackDisplayStateTest {
    @Test
    fun displayErrorStaysWithinHalfAPixelAtDifferentSizesAndPlaybackSpeeds() {
        for (width in listOf(151, 302, 600, 1_200)) {
            for (duration in listOf(10_000L, 300_000L, 7_200_000L)) {
                for (speed in listOf(0.5f, 1f, 3f)) {
                    for (tick in 0..600) {
                        val fraction = (tick * 100L * speed / duration).coerceIn(0f, 1f)
                        val displayed = progressAtPixel(fraction, width)
                        assertTrue(abs(displayed - fraction) * width <= 0.501f)
                    }
                }
            }
        }
    }

    @Test
    fun idleFiveMinuteTrackPublishesFewerThanHalfThePreviousDisplayUpdates() {
        val positions = (10_000L..70_000L step 100L).toList()
        val fullPlayer = positions.map { progressAtPixel(it / 300_000f, 600) to it / 1_000L }
        val miniPlayer = positions.map { progressAtPixel(it / 300_000f, 302) }
        val oldMiniPlayer = positions.map { (it / 300_000f * 1_000).roundToInt() }

        assertTrue(fullPlayer.distinct().size < positions.size / 2)
        assertTrue(miniPlayer.distinct().size < oldMiniPlayer.distinct().size / 2)
    }

    @Test
    fun seeksAndResizesUseTheCurrentSampleWithoutWaitingForATimer() {
        assertEquals(0.5f, progressAtPixel(0.5f, 600))
        assertEquals(0.1f, progressAtPixel(0.1f, 600))
        assertEquals(0.9f, progressAtPixel(0.9f, 600))
        assertEquals(0.501f, progressAtPixel(0.501f, 1_000))
        assertEquals(0.5f, progressAtPixel(0.501f, 100))
    }

    @Test
    fun invalidValuesAndUnmeasuredTracksAreSafeAndEndpointsAreExact() {
        for (fraction in listOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)) {
            assertEquals(0f, progressAtPixel(fraction, 600))
        }
        assertEquals(0.5f, progressAtPixel(0.5f, 0))
        assertEquals(0.5f, progressAtPixel(0.5f, -1))
        assertEquals(0f, progressAtPixel(-0.5f, 302))
        assertEquals(0f, progressAtPixel(0f, 302))
        assertEquals(1f, progressAtPixel(1f, 302))
        assertEquals(1f, progressAtPixel(1.5f, 302))
    }
}
