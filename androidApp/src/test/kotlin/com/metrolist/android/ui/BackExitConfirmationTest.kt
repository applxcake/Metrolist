package com.metrolist.android.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackExitConfirmationTest {
    @Test
    fun secondBackWithinWindowExitsAndConsumesConfirmation() {
        val confirmation = BackExitConfirmation()
        assertFalse(confirmation.onBack(0))
        assertTrue(confirmation.onBack(1_999))
        assertFalse(confirmation.onBack(2_000))
    }

    @Test
    fun expiredConfirmationStartsANewWindow() {
        val confirmation = BackExitConfirmation()
        assertFalse(confirmation.onBack(100))
        assertFalse(confirmation.onBack(2_100))
        assertTrue(confirmation.onBack(2_101))
    }

    @Test
    fun leavingRootOrPausingClearsPendingConfirmation() {
        val confirmation = BackExitConfirmation()
        assertFalse(confirmation.onBack(100))
        confirmation.reset()
        assertFalse(confirmation.onBack(200))
        assertTrue(confirmation.onBack(300))
    }
}
