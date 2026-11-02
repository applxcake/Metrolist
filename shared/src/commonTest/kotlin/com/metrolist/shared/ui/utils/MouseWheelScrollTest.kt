package com.metrolist.shared.ui.utils

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Density
import kotlin.test.Test
import kotlin.test.assertEquals

class MouseWheelScrollTest {
    @Test
    fun desktopFactorsScaleFractionalTrackpadDeltasAndShiftWheelWithDensity() {
        val factors = desktopMouseScrollFactors(Density(1.25f))
        assertEquals(30f, mouseWheelDelta(Offset(0.5f, 2f), true, false, false, factors))
        assertEquals(-30f, mouseWheelDelta(Offset(0.5f, 2f), true, false, true, factors))
        assertEquals(120f, mouseWheelDelta(Offset(0f, 2f), true, true, false, factors))
        assertEquals(0f, mouseWheelDelta(Offset(0f, 2f), true, false, false, factors))
        assertEquals(-120f, mouseWheelDelta(Offset(0f, 2f), false, false, false, factors))
    }

    @Test
    fun mobileCarouselUsesNativeHorizontalOrShiftWheelAndLeavesVerticalPageScrollingAlone() {
        val factors = MouseScrollFactors(horizontal = 48f, vertical = 64f)
        assertEquals(0f, mouseWheelDelta(Offset(0f, 2f), true, false, false, factors))
        assertEquals(96f, mouseWheelDelta(Offset(0f, 2f), true, true, false, factors))
        assertEquals(-96f, mouseWheelDelta(Offset(0f, 2f), true, true, true, factors))
        assertEquals(48f, mouseWheelDelta(Offset(1f, 2f), true, true, false, factors))
        assertEquals(-48f, mouseWheelDelta(Offset(-1f, 0f), true, false, false, factors))
    }

    @Test
    fun desktopCarouselMapsVerticalWheelAndPreservesHorizontalTrackpadAndRtl() {
        val factors = desktopMouseScrollFactors(Density(1.25f))

        fun delta(
            offset: Offset,
            rtl: Boolean = false,
        ) = mouseWheelDelta(offset, horizontal = true, verticalToHorizontal = true, rtl = rtl, factors = factors)

        assertEquals(120f, delta(Offset(0f, 2f)))
        assertEquals(-120f, delta(Offset(0f, -2f)))
        assertEquals(-120f, delta(Offset(0f, 2f), rtl = true))
        assertEquals(30f, delta(Offset(0.5f, 2f)))
        assertEquals(-30f, delta(Offset(0.5f, 2f), rtl = true))
        assertEquals(0f, delta(Offset.Zero))
    }

    @Test
    fun sheetWheelUsesThePlatformVerticalFactorInTheSameDirectionAsContentScrolling() {
        val factors = MouseScrollFactors(horizontal = 48f, vertical = 72f)
        assertEquals(-144f, mouseWheelDelta(Offset(0f, 2f), false, false, false, factors))
        assertEquals(72f, mouseWheelDelta(Offset(0f, -1f), false, false, true, factors))
        assertEquals(0f, mouseWheelDelta(Offset(2f, 0f), false, false, false, factors), absoluteTolerance = 0f)
    }
}
