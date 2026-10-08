package com.metrolist.desktop.utils

import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.ThemeMode
import dev.nucleusframework.darkmodedetector.getPlatformDarkModeDetector

object ThemeUtils {
    private val detector =
        try {
            getPlatformDarkModeDetector()
        } catch (_: LinkageError) {
            null
        } catch (_: Exception) {
            null
        }

    init {
        // Initialize system theme detection
        updateSystemTheme()

        // Register listener for theme changes
        try {
            detector?.registerListener { isDark -> Settings.shared.systemInDarkTheme = isDark }
        } catch (_: LinkageError) {
        } catch (_: Exception) {
        }
    }

    private fun updateSystemTheme() {
        try {
            val isDark = detector?.isDark() ?: return
            Settings.shared.systemInDarkTheme = isDark
        } catch (_: LinkageError) {
        } catch (_: Exception) {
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
                    val isDark = detector?.isDark() ?: Settings.shared.systemInDarkTheme
                    // Update setting to keep it in sync
                    Settings.shared.systemInDarkTheme = isDark
                    isDark
                } catch (_: LinkageError) {
                    Settings.shared.systemInDarkTheme
                } catch (_: Exception) {
                    Settings.shared.systemInDarkTheme
                }
            }
        }
}
