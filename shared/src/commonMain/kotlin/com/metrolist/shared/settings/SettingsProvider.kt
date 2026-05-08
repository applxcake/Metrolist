package com.metrolist.shared.settings

import com.russhwolf.settings.Settings

/**
 * Platform-specific Settings instance for multiplatform preferences.
 *
 * Android: Backed by DataStore (preserves existing preferences from standalone Metrolist)
 * Desktop: Backed by java.util.prefs.Preferences (via multiplatform-settings-no-arg)
 */
expect val settings: Settings
