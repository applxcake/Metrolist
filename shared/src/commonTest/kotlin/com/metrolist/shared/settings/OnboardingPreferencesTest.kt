package com.metrolist.shared.settings

import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OnboardingPreferencesTest {
    @Test
    fun preferencesPersistIndependentlyWithoutCompletingOnboarding() {
        val backing = MapSettings()
        val settings = Settings(backing)
        settings.appLanguage = "SYSTEM"
        assertEquals("SYSTEM", Settings(backing).appLanguage)
        settings.lyricsAiTranslationEnabled = true
        assertTrue(Settings(backing).lyricsAiTranslationEnabled)
        settings.lyricsRomanizationEnabled = true
        assertTrue(Settings(backing).lyricsRomanizationEnabled)
        settings.musicVideoPlaybackEnabled = false
        assertFalse(Settings(backing).musicVideoPlaybackEnabled)
        settings.castEnabled = false
        val restored = Settings(backing)
        assertFalse(restored.castEnabled)
        assertTrue(restored.showPlayerCastButton)
        assertTrue(restored.showPlayerVideoButton)
        assertFalse(restored.desktopOnboardingComplete)
        settings.lyricsAiTranslationEnabled = false
        settings.lyricsRomanizationEnabled = false
        settings.musicVideoPlaybackEnabled = true
        settings.castEnabled = true
        val updated = Settings(backing)
        assertFalse(updated.lyricsAiTranslationEnabled)
        assertFalse(updated.lyricsRomanizationEnabled)
        assertTrue(updated.musicVideoPlaybackEnabled)
        assertTrue(updated.castEnabled)
    }

    @Test
    fun globalCastDisableOverridesVisibilityWithoutErasingAppearanceChoice() {
        val settings = Settings(MapSettings())
        assertTrue(settings.isPlayerCastButtonVisible)
        settings.castEnabled = false
        assertFalse(settings.isPlayerCastButtonVisible)
        assertTrue(settings.showPlayerCastButton)
        settings.showPlayerCastButton = false
        settings.castEnabled = true
        assertFalse(settings.isPlayerCastButtonVisible)
        settings.showPlayerVideoButton = false
        val restored = Settings(MapSettings())
        restored.importPortableSettings(settings.exportPortableSettings())
        assertTrue(restored.castEnabled)
        assertFalse(restored.showPlayerCastButton)
        assertFalse(restored.showPlayerVideoButton)
    }
}
