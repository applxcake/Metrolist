package com.metrolist.shared.ui.utils

import androidx.compose.ui.geometry.Offset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MouseDragScrollTest {
    @Test
    fun smallMovementsLeaveTapsUnclaimedAndAccumulateBeforeScrolling() {
        val drag = MouseDragSlop(horizontal = false, touchSlop = 10f)
        assertNull(drag.delta(Offset(1f, 4f)))
        assertNull(drag.delta(Offset(-1f, 6f)))
        assertFalse(drag.rejected)
        assertEquals(3f, drag.delta(Offset(1f, 3f)))
        assertEquals(-5f, drag.delta(Offset(0f, -5f)))
    }

    @Test
    fun verticalSwipeOverCarouselBelongsOnlyToPage() {
        val page = MouseDragSlop(horizontal = false, touchSlop = 10f)
        val shelf = MouseDragSlop(horizontal = true, touchSlop = 10f)
        val movement = Offset(12f, -20f)
        assertEquals(-10f, page.delta(movement))
        assertNull(shelf.delta(movement))
        assertTrue(shelf.rejected)
        assertNull(shelf.delta(Offset(100f, 0f)))
        assertEquals(2f, page.delta(Offset(100f, 2f)))
    }

    @Test
    fun horizontalSwipeOverPageBelongsOnlyToCarousel() {
        val page = MouseDragSlop(horizontal = false, touchSlop = 10f)
        val shelf = MouseDragSlop(horizontal = true, touchSlop = 10f)
        val movement = Offset(-20f, 12f)
        assertNull(page.delta(movement))
        assertTrue(page.rejected)
        assertEquals(-10f, shelf.delta(movement))
        assertNull(page.delta(Offset(0f, 100f)))
        assertEquals(3f, shelf.delta(Offset(3f, 100f)))
    }

    @Test
    fun diagonalTieHasOneOwner() {
        val movement = Offset(20f, 20f)
        assertNull(MouseDragSlop(horizontal = true, touchSlop = 10f).delta(movement))
        assertEquals(10f, MouseDragSlop(horizontal = false, touchSlop = 10f).delta(movement))
    }

    @Test
    fun backAndForthJitterDoesNotStartScrolling() {
        val drag = MouseDragSlop(horizontal = false, touchSlop = 10f)
        repeat(20) {
            assertNull(drag.delta(Offset(2f, 9f)))
            assertNull(drag.delta(Offset(-2f, -9f)))
        }
        assertFalse(drag.rejected)
        assertEquals(-2f, drag.delta(Offset(0f, -12f)))
    }
}
