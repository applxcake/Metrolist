/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.settings

import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ThemeSettingsTest {
    @Test
    fun autoPureBlackFollowsSystemDarkModeOnlyWhenEnabled() {
        val settings = Settings(MapSettings())

        for (enabled in listOf(false, true)) {
            settings.autoPureBlack = enabled
            for (systemDark in listOf(false, true, false)) {
                settings.systemInDarkTheme = systemDark
                assertEquals(systemDark, settings.getCurrentThemeIsDark())
                assertEquals(enabled && systemDark, settings.isPureBlackTheme())
                assertEquals(ThemeMode.AUTO, settings.themeMode)
            }
        }
    }

    @Test
    fun explicitModesIgnoreTheAutoPreference() {
        val settings = Settings(MapSettings())

        for (enabled in listOf(false, true)) {
            settings.autoPureBlack = enabled
            for (systemDark in listOf(false, true)) {
                settings.systemInDarkTheme = systemDark
                for (mode in listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.PURE_BLACK)) {
                    settings.themeMode = mode
                    assertEquals(mode != ThemeMode.LIGHT, settings.getCurrentThemeIsDark())
                    assertEquals(mode == ThemeMode.PURE_BLACK, settings.isPureBlackTheme())
                }
            }
        }
    }

    @Test
    fun androidUsesCurrentDarkStateInsteadOfStoredSystemState() {
        val settings = Settings(MapSettings()).apply { autoPureBlack = true }

        settings.systemInDarkTheme = false
        assertTrue(settings.isPureBlackTheme(darkTheme = true))
        settings.systemInDarkTheme = true
        assertFalse(settings.isPureBlackTheme(darkTheme = false))
    }

    @Test
    fun autoPureBlackIsOptInAndSurvivesReloadAndBackup() {
        val backing = MapSettings()
        val settings = Settings(backing)
        assertFalse(settings.autoPureBlack)
        settings.autoPureBlack = true
        settings.themeMode = ThemeMode.DARK
        settings.themeMode = ThemeMode.AUTO

        val reloaded = Settings(backing)
        assertTrue(reloaded.autoPureBlack)
        assertEquals(ThemeMode.AUTO, reloaded.themeMode)

        val restored = Settings(MapSettings())
        restored.importBackupSettings(reloaded.exportBackupSettings())
        assertTrue(restored.autoPureBlack)
        assertEquals(ThemeMode.AUTO, restored.themeMode)
        restored.systemInDarkTheme = true
        assertTrue(restored.isPureBlackTheme())
        restored.autoPureBlack = false
        assertFalse(restored.isPureBlackTheme())
    }
}
