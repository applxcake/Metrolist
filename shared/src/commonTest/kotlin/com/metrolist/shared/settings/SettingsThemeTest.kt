package com.metrolist.shared.settings

import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SettingsThemeTest {
    @Test
    fun autoModeFollowsSystemThemeWithoutChangingSelection() {
        val settings =
            Settings(
                MapSettings(
                    "themeMode" to ThemeMode.AUTO.name,
                    "systemInDarkTheme" to true,
                ),
            )

        settings.pureBlack = true
        assertTrue(settings.getCurrentThemeIsDark())
        assertTrue(settings.isPureBlackTheme())
        assertEquals(ThemeMode.AUTO, settings.themeMode)

        settings.systemInDarkTheme = false

        assertFalse(settings.getCurrentThemeIsDark())
        assertFalse(settings.isPureBlackTheme())
        assertEquals(ThemeMode.AUTO, settings.themeMode)
    }
}
