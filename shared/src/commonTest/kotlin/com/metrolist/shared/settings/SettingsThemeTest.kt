package com.metrolist.shared.settings

import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SettingsThemeTest {
    @Test
    fun pureBlackIsAThemeMode() {
        val settings = Settings(MapSettings("systemInDarkTheme" to true))

        assertTrue(settings.getCurrentThemeIsDark())
        assertFalse(settings.isPureBlackTheme())

        settings.systemInDarkTheme = false

        assertFalse(settings.getCurrentThemeIsDark())
        assertFalse(settings.isPureBlackTheme())
        assertEquals(ThemeMode.AUTO, settings.themeMode)

        settings.themeMode = ThemeMode.PURE_BLACK

        assertTrue(settings.getCurrentThemeIsDark())
        assertTrue(settings.isPureBlackTheme())
        assertEquals(ThemeMode.PURE_BLACK, settings.themeMode)

        settings.themeMode = ThemeMode.DARK

        assertTrue(settings.getCurrentThemeIsDark())
        assertFalse(settings.isPureBlackTheme())
    }
}
