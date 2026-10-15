package com.metrolist.desktop.web

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LinuxWebViewBoundsTest {
    @Test
    fun convertsUnscaledAwtCanvasToGtkLogicalBounds() {
        assertEquals(LinuxWebViewBounds(479, 526), linuxWebViewBounds(958, 1052, 1.0, 1.0, 2))
        assertEquals(LinuxWebViewBounds(958, 1052), linuxWebViewBounds(958, 1052, 1.0, 1.0, 1))
    }

    @Test
    fun preservesSizeWhenBothToolkitsApplyTheSameScale() {
        assertEquals(LinuxWebViewBounds(600, 700), linuxWebViewBounds(600, 700, 2.0, 2.0, 2))
    }

    @Test
    fun convertsFractionalAndIndependentAwtScaleFactors() {
        assertEquals(LinuxWebViewBounds(375, 525), linuxWebViewBounds(600, 700, 1.25, 1.5, 2))
    }

    @Test
    fun roundsOddPixelSizesAndKeepsSmallNativeBoundsPositive() {
        assertEquals(LinuxWebViewBounds(480, 527), linuxWebViewBounds(959, 1053, 1.0, 1.0, 2))
        assertEquals(LinuxWebViewBounds(1, 1), linuxWebViewBounds(1, 1, 1.0, 1.0, 3))
    }

    @Test
    fun rejectsInvalidToolkitScaleFactors() {
        assertFailsWith<IllegalArgumentException> { linuxWebViewBounds(600, 700, 1.0, 1.0, 0) }
        assertFailsWith<IllegalArgumentException> { linuxWebViewBounds(600, 700, 0.0, 1.0, 1) }
        assertFailsWith<IllegalArgumentException> { linuxWebViewBounds(600, 700, 1.0, Double.NaN, 1) }
    }
}
