/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import com.materialkolor.PaletteStyle
import com.materialkolor.rememberDynamicColorScheme
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.ThemePaletteStyle

@Composable
actual fun rememberDynamicColorScheme(
    seedColor: Color,
    isDark: Boolean,
): ColorScheme {
    val paletteStyle =
        when (Settings.shared.themePaletteStyle) {
            ThemePaletteStyle.TONAL_SPOT -> PaletteStyle.TonalSpot
            ThemePaletteStyle.VIBRANT -> PaletteStyle.Vibrant
            ThemePaletteStyle.EXPRESSIVE -> PaletteStyle.Expressive
            ThemePaletteStyle.RAINBOW -> PaletteStyle.Rainbow
            ThemePaletteStyle.FRUIT_SALAD -> PaletteStyle.FruitSalad
            ThemePaletteStyle.MONOCHROME -> PaletteStyle.Monochrome
            ThemePaletteStyle.NEUTRAL -> PaletteStyle.Neutral
        }

    return rememberDynamicColorScheme(
        seedColor = seedColor,
        isDark = isDark,
        style = paletteStyle,
    )
}

@Composable
actual fun localeAwareSystemFontFamily(languageTag: String): FontFamily = FontFamily.Default

@Suppress("SameReturnValue")
actual class ThemeColorExtractor {
    actual fun extractSeedColor(image: Any): Color = DefaultThemeColor

    actual fun extractGradientColors(
        image: Any,
        fallback: Color,
    ): List<Color> = getGradientColors(fallback)

    actual fun isArtworkBright(image: Any): Boolean = false
}
