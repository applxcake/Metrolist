/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.state

import com.russhwolf.settings.PreferencesSettings
import com.russhwolf.settings.Settings
import java.util.prefs.Preferences

object AppSettings {
    val settings: Settings = PreferencesSettings(
        Preferences.userNodeForPackage(AppState::class.java)
    )
}
