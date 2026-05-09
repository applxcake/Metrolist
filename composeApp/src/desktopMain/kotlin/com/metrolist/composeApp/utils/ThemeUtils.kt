package com.metrolist.composeApp.utils

import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.ThemeMode

object ThemeUtils {
    fun getCurrentThemeIsDark(): Boolean =
        when (Settings.shared.themeMode) {
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
            ThemeMode.PURE_BLACK -> true
            ThemeMode.AUTO -> {
                try {
                    val osName = System.getProperty("os.name").lowercase()
                    when {
                        osName.contains("windows") -> {
                            val process = ProcessBuilder("reg", "query", "HKEY_CURRENT_USER\\SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize", "/v", "AppsUseLightTheme").start()
                            val output = process.inputStream.readBytes().toString(Charsets.UTF_8)
                            process.waitFor()
                            output.contains("0x0")
                        }
                        osName.contains("mac") -> {
                            val process = ProcessBuilder("defaults", "read", "-g", "AppleInterfaceStyle").start()
                            val output = process.inputStream.readBytes().toString(Charsets.UTF_8)
                            process.waitFor()
                            output.trim().lowercase() == "dark"
                        }
                        osName.contains("linux") -> {
                            val process = ProcessBuilder("gsettings", "get", "org.gnome.desktop.interface", "gtk-theme").start()
                            val output = process.inputStream.readBytes().toString(Charsets.UTF_8)
                            process.waitFor()
                            val theme = output.trim().lowercase()
                            theme.contains("dark") || theme.contains("night")
                        }
                        else -> Settings.shared.pureBlack
                    }
                } catch (_: Exception) {
                    Settings.shared.pureBlack
                }
            }
        }
}
