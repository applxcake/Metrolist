package com.metrolist.android.ui.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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
    fun canvasWithoutAnimatedCoverFallsBackToStaticArtwork() {
        assertTrue(shouldShowStaticPlayerArtwork(false, false, null))
        assertTrue(shouldShowStaticPlayerArtwork(false, true, null))
        assertFalse(shouldShowStaticPlayerArtwork(false, true, "canvas"))
        assertFalse(shouldShowStaticPlayerArtwork(true, false, null))
    }

    @Test
    fun fullScreenLoadingYieldsToVisibleVideoTransitionIndicator() {
        assertTrue(shouldShowPlayerLoadingScreen(true, false))
        assertFalse(shouldShowPlayerLoadingScreen(true, true))
        assertFalse(shouldShowPlayerLoadingScreen(false, false))
    }
}
