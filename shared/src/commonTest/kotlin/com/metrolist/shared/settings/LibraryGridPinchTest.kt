package com.metrolist.shared.settings

import kotlin.test.Test
import kotlin.test.assertEquals

class LibraryGridPinchTest {
    @Test
    fun pinchAccumulatesSmallMovementsAndIgnoresJitter() {
        val pinch = LibraryGridPinch(3)
        assertEquals(3, pinch.zoomBy(0.95f))
        assertEquals(3, pinch.zoomBy(0.95f))
        assertEquals(3, pinch.zoomBy(0.95f))
        assertEquals(4, pinch.zoomBy(0.9f))
        assertEquals(4, pinch.zoomBy(1.01f))
        assertEquals(4, pinch.zoomBy(0.99f))
        assertEquals(3, pinch.zoomBy(1.3f))
    }

    @Test
    fun pinchCanCrossMultipleColumnsInEitherDirection() {
        val pinch = LibraryGridPinch(2)
        assertEquals(5, pinch.zoomBy(0.5f))
        assertEquals(2, pinch.zoomBy(2f))
    }

    @Test
    fun reversingAtEitherLimitDoesNotRequireUndoingExcessZoom() {
        val pinch = LibraryGridPinch(3)
        assertEquals(2, pinch.zoomBy(10f))
        assertEquals(3, pinch.zoomBy(0.8f))
        assertEquals(5, pinch.zoomBy(0.01f))
        assertEquals(4, pinch.zoomBy(1.25f))
    }

    @Test
    fun invalidZoomDoesNotChangeColumnsOrAccumulate() {
        val pinch = LibraryGridPinch(3)
        for (factor in listOf(0f, -1f, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)) {
            assertEquals(3, pinch.zoomBy(factor))
        }
        assertEquals(2, pinch.zoomBy(1.25f))
    }
}
