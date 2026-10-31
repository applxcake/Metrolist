package com.metrolist.shared.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class LazyListScrollbarTest {
    @Test
    fun largePlaylistDragTargetsItemsWithoutPixelScrollingThroughEveryRow() {
        var target = 0f
        repeat(10) {
            target = scrollbarDragTarget(target, 80f, 4690f, 800f)
        }
        assertEquals(4690f, target, absoluteTolerance = 0.001f)
        assertEquals(0f, scrollbarDragTarget(target, -1600f, 4690f, 800f))
        assertEquals(4690f, scrollbarDragTarget(target, 800f, 4690f, 800f))
        assertEquals(5f, scrollbarDragTarget(0f, 400f, 10f, 800f))
    }

    @Test
    fun partialRowsKeepTheirOffsetAndBottomRequestsTheFinalItem() {
        val maxScroll = 100 * 100f - 950f
        val middle = scrollbarDragTarget(0f, 400f, maxScroll, 800f)
        assertEquals(45 to 25, scrollbarScrollPosition(middle, maxScroll, 100, 10000))
        val bottom = scrollbarDragTarget(middle, 400f, maxScroll, 800f)
        assertEquals(9050f, bottom)
        assertEquals(99 to 0, scrollbarScrollPosition(bottom, maxScroll, 100, 10000))
        assertEquals(90 to 49, scrollbarScrollPosition(bottom - 1f, maxScroll, 100, 10000))
        assertEquals(0 to 0, scrollbarScrollPosition(-10f, maxScroll, 100, 10000))
    }

    @Test
    fun draggingStartsAtTheExistingPartialRowAndClampsOvershoot() {
        assertEquals(50 to 25, scrollbarScrollPosition(scrollbarDragTarget(25f, 400f, 10000f, 800f), 10000f, 110, 11000))
        assertEquals(109 to 0, scrollbarScrollPosition(scrollbarDragTarget(25f, 1600f, 10000f, 800f), 10000f, 110, 11000))
        assertEquals(0 to 0, scrollbarScrollPosition(10f, 0f, 0, 0))
        assertEquals(0 to 0, scrollbarScrollPosition(10f, 0f, 1, 100))
    }

    @Test
    fun dragWithNoScrollableItemsStaysAtStart() {
        assertEquals(0f, scrollbarDragTarget(0f, 10f, 0f, 800f))
        assertEquals(0f, scrollbarDragTarget(0f, 10f, 4690f, 0f))
    }

    @Test
    fun scrollbarThumbTracksViewportAndClampsStaleOffsets() {
        val middle = assertNotNull(scrollbarMetrics(2000, 400, 800, 500f, 32f))
        assertEquals(100f, middle.thumbLength)
        assertEquals(200f, middle.thumbOffset)
        assertEquals(1600f, middle.maxScroll)
        val start = assertNotNull(scrollbarMetrics(2000, 400, -100, 500f, 32f))
        assertEquals(0f, start.thumbOffset)
        val end = assertNotNull(scrollbarMetrics(2000, 400, 5000, 500f, 32f))
        assertEquals(400f, end.thumbOffset)
    }

    @Test
    fun scrollbarMinimumThumbFitsEvenOnNarrowTracks() {
        val longList = assertNotNull(scrollbarMetrics(100000, 400, 49800, 500f, 32f))
        assertEquals(32f, longList.thumbLength)
        assertEquals(234f, longList.thumbOffset)
        val narrow = assertNotNull(scrollbarMetrics(100000, 400, 49800, 20f, 32f))
        assertEquals(20f, narrow.thumbLength)
        assertEquals(0f, narrow.thumbOffset)
    }

    @Test
    fun scrollbarIsAbsentUntilThereIsMeasuredOverflow() {
        assertNull(scrollbarMetrics(0, 400, 0, 500f, 32f))
        assertNull(scrollbarMetrics(2000, 0, 0, 500f, 32f))
        assertNull(scrollbarMetrics(400, 400, 0, 500f, 32f))
        assertNull(scrollbarMetrics(200, 400, 0, 500f, 32f))
        assertNull(scrollbarMetrics(2000, 400, 0, 0f, 32f))
    }
}
