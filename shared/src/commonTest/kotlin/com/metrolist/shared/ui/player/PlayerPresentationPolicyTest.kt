package com.metrolist.shared.ui.player

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlayerPresentationPolicyTest {
    @Test
    fun musicVideoRequiresActiveVisibleVideoMode() {
        assertTrue(shouldShowMusicVideoSurface(true, true, true))
        assertFalse(shouldShowMusicVideoSurface(false, true, true))
        assertFalse(shouldShowMusicVideoSurface(true, false, true))
        assertFalse(shouldShowMusicVideoSurface(true, true, false))
        assertFalse(shouldShowMusicVideoSurface(true, true, true, presentationAllowed = false))
    }

    @Test
    fun fullScreenLoadingYieldsToVisibleVideoTransitionIndicator() {
        assertTrue(shouldShowPlayerLoadingScreen(true, false))
        assertFalse(shouldShowPlayerLoadingScreen(true, true))
        assertFalse(shouldShowPlayerLoadingScreen(false, false))
    }
}
