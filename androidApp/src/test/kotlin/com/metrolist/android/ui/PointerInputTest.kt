package com.metrolist.android.ui

import android.view.InputDevice
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PointerInputTest {
    @Test
    fun miceAndTrackpadsArePrecisePointersButTouchscreensPensAndKeyboardsAreNot() {
        for (source in listOf(
            InputDevice.SOURCE_MOUSE,
            InputDevice.SOURCE_TOUCHPAD,
            InputDevice.SOURCE_MOUSE or InputDevice.SOURCE_KEYBOARD,
        )) {
            assertTrue(hasPrecisePointer(source))
        }
        for (source in listOf(
            0,
            InputDevice.SOURCE_TOUCHSCREEN,
            InputDevice.SOURCE_STYLUS,
            InputDevice.SOURCE_KEYBOARD,
            InputDevice.SOURCE_JOYSTICK,
        )) {
            assertFalse(hasPrecisePointer(source))
        }
    }
}
