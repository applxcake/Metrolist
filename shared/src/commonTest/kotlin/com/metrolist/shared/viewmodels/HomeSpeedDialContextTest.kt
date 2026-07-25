package com.metrolist.shared.viewmodels

import com.metrolist.shared.model.Chip
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeSpeedDialContextTest {
    @Test
    fun globalPinsOnlyApplyToUnfilteredHome() {
        assertTrue(shouldApplyGlobalSpeedDialPins(null))
        assertFalse(shouldApplyGlobalSpeedDialPins(Chip(title = "Focus", params = "focus")))
    }
}
