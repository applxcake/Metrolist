package com.metrolist.android.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopCaptionBarTest {
    @Test
    fun leavesRoomForSystemControlsOnBothSides() {
        assertEquals(48 until 856, captionContentArea(1000, listOf(856 until 1000, 0 until 48)))
    }

    @Test
    fun narrowWindowsKeepTheCaptionGapBetweenNativeControls() {
        for (width in listOf(320, 600, 839)) {
            assertEquals(48 until width - 144, captionContentArea(width, listOf(0 until 48, width - 144 until width)))
        }
    }

    @Test
    fun mergesOverlappingControlsAndChoosesTheLargestGap() {
        assertEquals(100 until 600, captionContentArea(1000, listOf(0 until 60, 40 until 100, 600 until 650, 900 until 1000)))
    }

    @Test
    fun clipsOffWindowBoundsAndHandlesAnEmptyCaption() {
        assertEquals(20 until 900, captionContentArea(1000, listOf(-20 until 20, 900..Int.MAX_VALUE)))
        assertEquals(0 until 1000, captionContentArea(1000, emptyList()))
        assertTrue(captionContentArea(1000, listOf(0 until 1000)).isEmpty())
        assertTrue(captionContentArea(0, emptyList()).isEmpty())
    }
}
