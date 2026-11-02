package com.metrolist.shared.ui.utils

import java.awt.Component
import java.awt.event.InputEvent
import java.awt.event.MouseEvent
import java.awt.event.MouseWheelEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class DesktopScrollEventTest {
    private val xToolkit = "sun.awt.X11.XToolkit"

    @Test
    fun x11HorizontalButtonsBecomeOneShiftWheelTickAtTheOriginalPosition() {
        for ((button, rotation) in listOf(4 to -1, 5 to 1)) {
            val modifiers = InputEvent.CTRL_DOWN_MASK or InputEvent.getMaskForButton(button)
            val press = mouseEvent(button, MouseEvent.MOUSE_PRESSED, modifiers)
            val wheel = assertIs<MouseWheelEvent>(desktopScrollEvent(press, xToolkit))
            assertSame(press.component, wheel.component)
            assertEquals(press.`when`, wheel.`when`)
            assertEquals(press.point, wheel.point)
            assertEquals(press.locationOnScreen, wheel.locationOnScreen)
            assertEquals(rotation, wheel.wheelRotation)
            assertEquals(rotation.toDouble(), wheel.preciseWheelRotation)
            assertEquals(MouseWheelEvent.WHEEL_UNIT_SCROLL, wheel.scrollType)
            assertEquals(3, wheel.scrollAmount)
            assertEquals(InputEvent.CTRL_DOWN_MASK or InputEvent.SHIFT_DOWN_MASK, wheel.modifiersEx)
            assertFalse(wheel.isPopupTrigger)
            assertEquals(MouseEvent.NOBUTTON, wheel.button)
            assertNull(desktopScrollEvent(mouseEvent(button, MouseEvent.MOUSE_RELEASED), xToolkit))
            assertNull(desktopScrollEvent(mouseEvent(button, MouseEvent.MOUSE_CLICKED), xToolkit))
        }
    }

    @Test
    fun otherToolkitsAndX11NavigationButtonsKeepTheirOriginalEvents() {
        for (toolkit in listOf(xToolkit, "sun.awt.windows.WToolkit", "sun.lwawt.macosx.LWCToolkit", "sun.awt.wl.WLToolkit")) {
            for (button in 1..7) {
                if (toolkit == xToolkit && button in 4..5) continue
                val event = mouseEvent(button, MouseEvent.MOUSE_PRESSED)
                assertSame(event, desktopScrollEvent(event, toolkit))
            }
        }
        val consumed = mouseEvent(4, MouseEvent.MOUSE_PRESSED).apply { consume() }
        assertSame(consumed, desktopScrollEvent(consumed, xToolkit))
        assertTrue(consumed.isConsumed)
        val move = mouseEvent(4, MouseEvent.MOUSE_MOVED)
        assertSame(move, desktopScrollEvent(move, xToolkit))
    }

    @Test
    fun nativeWheelEventsKeepFractionalRotationAndAreNeverTranslatedTwice() {
        for (modifiers in listOf(0, InputEvent.SHIFT_DOWN_MASK)) {
            val wheel =
                MouseWheelEvent(
                    ComponentSource,
                    MouseEvent.MOUSE_WHEEL,
                    123L,
                    modifiers,
                    2,
                    3,
                    20,
                    30,
                    0,
                    false,
                    MouseWheelEvent.WHEEL_UNIT_SCROLL,
                    3,
                    0,
                    0.125,
                )
            assertSame(wheel, desktopScrollEvent(wheel, xToolkit))
        }
        val translated = desktopScrollEvent(mouseEvent(4, MouseEvent.MOUSE_PRESSED), xToolkit)!!
        assertSame(translated, desktopScrollEvent(translated, xToolkit))
    }

    private fun mouseEvent(
        button: Int,
        id: Int,
        modifiers: Int = 0,
    ): MouseEvent =
        // Avoid requiring physical extra mouse buttons on the test host.
        object : MouseEvent(ComponentSource, id, 123L, modifiers, 2, 3, 20, 30, 1, false, MouseEvent.NOBUTTON) {
            override fun getButton(): Int = button
        }

    private object ComponentSource : Component()
}
