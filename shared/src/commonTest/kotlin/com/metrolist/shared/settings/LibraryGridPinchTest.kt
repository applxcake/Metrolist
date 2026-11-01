package com.metrolist.shared.settings

import kotlin.test.Test
import kotlin.test.assertEquals

class LibraryGridPinchTest {
    @Test
    fun incidentalTouchAndSmallMovementsKeepAdaptiveColumnCount() {
        val pinch = LibraryGridPinch(3)
        assertEquals(3, pinch.zoomBy(1f))
        assertEquals(3, pinch.zoomBy(1.1f))
        assertEquals(3, pinch.zoomBy(1.1f))
        assertEquals(2, pinch.zoomBy(1.1f))
    }

    @Test
    fun reversingAtGridLimitRespondsWithoutUndoingExcessZoom() {
        val pinch = LibraryGridPinch(2)
        assertEquals(2, pinch.zoomBy(3f))
        assertEquals(3, pinch.zoomBy(0.8f))
        assertEquals(3, pinch.zoomBy(Float.NaN))
        assertEquals(3, pinch.zoomBy(0f))
    }
}
