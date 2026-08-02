package com.metrolist.android.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerArtworkSwipePolicyTest {
    @Test
    fun artworkSwipeHonorsDeviceAndAccessibilityPolicies() {
        assertTrue(shouldEnableArtworkSwipe(true, isTv = false, touchExplorationEnabled = false))
        assertFalse(shouldEnableArtworkSwipe(true, isTv = true, touchExplorationEnabled = false))
        assertFalse(shouldEnableArtworkSwipe(true, isTv = false, touchExplorationEnabled = true))
    }

    @Test
    fun higherSensitivityLowersTheThreshold() {
        assertEquals(420f, artworkSwipeThresholdPx(1000f, 0f), 0.001f)
        assertEquals(180f, artworkSwipeThresholdPx(1000f, 100f), 0.001f)
    }
}
