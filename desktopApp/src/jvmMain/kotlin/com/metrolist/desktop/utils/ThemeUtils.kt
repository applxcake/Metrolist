package com.metrolist.desktop.utils

import androidx.compose.ui.graphics.Color
import com.jthemedetecor.OsThemeDetector
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.ThemeMode

object ThemeUtils {
    private val detector = OsThemeDetector.getDetector()

    init {
        // Initialize system theme detection
        updateSystemTheme()

        // Register listener for theme changes
        detector.registerListener { isDark ->
            Settings.shared.systemInDarkTheme = isDark
        }
    }

    private fun updateSystemTheme() {
        try {
            val isDark = detector.isDark
            Settings.shared.systemInDarkTheme = isDark
        } catch (_: Exception) {
            Settings.shared.systemInDarkTheme = false
        }
    }

    fun getCurrentThemeIsDark(): Boolean =
        when (Settings.shared.themeMode) {
            ThemeMode.LIGHT -> {
                false
            }

            ThemeMode.DARK -> {
                true
            }

            ThemeMode.PURE_BLACK -> {
                true
            }

            ThemeMode.AUTO -> {
                try {
                    val isDark = detector.isDark
                    // Update setting to keep it in sync
                    Settings.shared.systemInDarkTheme = isDark
                    isDark
                } catch (_: Exception) {
                    false // Default to light theme on error
                }
            }
        }

    fun registerThemeChangeListener(listener: (Boolean) -> Unit) {
        detector.registerListener { isDark ->
            listener(isDark)
        }
    }
}
