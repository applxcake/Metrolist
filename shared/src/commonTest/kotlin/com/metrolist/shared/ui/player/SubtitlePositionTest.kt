package com.metrolist.shared.ui.player

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertEquals

class SubtitlePositionTest {
    @Test
    fun everyEdgeKeepsTheWholeSubtitleInsideTheViewport() {
        val viewport = IntSize(1000, 500)
        val subtitle = IntSize(300, 80)
        assertEquals(IntOffset(-350, -420), clampSubtitleOffset(IntOffset(-2000, -2000), viewport, subtitle))
        assertEquals(IntOffset(350, 0), clampSubtitleOffset(IntOffset(2000, 2000), viewport, subtitle))
        assertEquals(IntOffset(12, -40), clampSubtitleOffset(IntOffset(12, -40), viewport, subtitle))
    }

    @Test
    fun resizingAndUnmeasuredBoundsCannotStrandTheSubtitle() {
        val dragged = IntOffset(350, -420)
        assertEquals(IntOffset(50, -120), clampSubtitleOffset(dragged, IntSize(400, 200), IntSize(300, 80)))
        assertEquals(IntOffset.Zero, clampSubtitleOffset(dragged, IntSize.Zero, IntSize(300, 80)))
        assertEquals(IntOffset.Zero, clampSubtitleOffset(dragged, IntSize(200, 50), IntSize(300, 80)))
    }
}
