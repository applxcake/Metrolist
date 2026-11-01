package com.metrolist.shared.ui.menu

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CursorContextMenuStateTest {
    @Test
    fun mouseAndTouchInvocationsUpdatePresentationAndWindowPosition() {
        val state = CursorContextMenuState()
        val density = Density(2f)
        assertFalse(state.isMouseInput)

        state.updateCursor(Offset(400f, 600f), density, PointerType.Mouse)
        state.open()
        assertTrue(state.isMouseInput)
        assertEquals(DpOffset(200.dp, 300.dp), state.offset)
        assertTrue(state.expanded)
        state.dismiss()
        assertFalse(state.expanded)

        for (type in listOf(PointerType.Touch, PointerType.Stylus, PointerType.Eraser, PointerType.Unknown)) {
            state.updateCursor(Offset(400f, 600f), density, PointerType.Mouse)
            state.updateCursor(Offset(100f, 200f), density, type)
            state.open()
            assertFalse(state.isMouseInput)
            assertEquals(DpOffset(50.dp, 100.dp), state.offset)
            state.dismiss()
        }

        state.updateCursor(Offset(40f, 80f), density, PointerType.Mouse)
        state.open()
        assertTrue(state.isMouseInput)
        assertEquals(DpOffset(20.dp, 40.dp), state.offset)
    }

    @Test
    fun keyboardInvocationClearsThePreviousCursorPosition() {
        val state = CursorContextMenuState()
        state.updateCursor(Offset(100f, 200f), Density(1f), PointerType.Mouse)
        state.open()
        state.dismiss()
        state.openAnchored()
        assertTrue(state.expanded)
        assertEquals(DpOffset.Zero, state.offset)
    }
}
