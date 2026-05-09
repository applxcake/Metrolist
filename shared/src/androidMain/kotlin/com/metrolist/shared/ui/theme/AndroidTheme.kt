/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.materialkolor.PaletteStyle
import com.materialkolor.rememberDynamicColorScheme

@Composable
actual fun rememberDynamicColorScheme(seedColor: Color, isDark: Boolean): ColorScheme {
    return rememberDynamicColorScheme(
        seedColor = seedColor,
        isDark = isDark,
        style = PaletteStyle.TonalSpot,
    )
}

actual class ThemeColorExtractor {
    actual fun extractSeedColor(image: Any): Color {
        return DefaultThemeColor
    }

    actual fun extractGradientColors(image: Any, fallback: Color): List<Color> {
        return getGradientColors(fallback)
    }

    actual fun isArtworkBright(image: Any): Boolean {
        return false
    }
}
