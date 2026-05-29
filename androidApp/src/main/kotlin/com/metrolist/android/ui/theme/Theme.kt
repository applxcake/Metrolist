/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.theme

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.rememberDynamicColorScheme
import com.materialkolor.score.Score
import com.metrolist.shared.ui.theme.DefaultThemeColor
import com.metrolist.shared.ui.theme.MetrolistShapes
import com.metrolist.shared.ui.theme.MetrolistTheme as SharedMetrolistTheme
import com.metrolist.shared.ui.theme.ThemeColorExtractor
import com.metrolist.shared.ui.theme.pureBlack

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MetrolistTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    pureBlack: Boolean = false,
    themeColor: Color = DefaultThemeColor,
    dynamicColor: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current

    // Determine if system dynamic colors should be used (Android S+ and dynamicColor enabled)
    val useSystemDynamicColor = !dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    // Select the appropriate color scheme generation method
    val baseColorScheme =
        if (useSystemDynamicColor) {
            // Use standard Material 3 dynamic color functions for system wallpaper colors
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            // Use materialKolor only when a specific seed color is provided or dynamic is disabled
            rememberDynamicColorScheme(
                seedColor = themeColor,
                isDark = darkTheme,
                specVersion = ColorSpec.SpecVersion.SPEC_2025,
                style = PaletteStyle.TonalSpot,
            )
        }

    // Apply pureBlack modification if needed
    val colorScheme =
        remember(baseColorScheme, pureBlack, darkTheme) {
            if (darkTheme && pureBlack) {
                baseColorScheme.pureBlack()
            } else {
                baseColorScheme
            }
        }

    // Use MaterialExpressiveTheme
    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        typography = getAppTypography(),
        shapes = MetrolistShapes,
        motionScheme = MotionScheme.expressive(),
        content = content,
    )
}

// Re-export shared ThemeColorExtractor for Android compatibility
typealias AndroidThemeColorExtractor = ThemeColorExtractor

fun Bitmap.extractThemeColor(): Color {
    val swatches =
        Palette
            .from(this)
            .maximumColorCount(8)
            .generate()
            .swatches
    if (swatches.isEmpty()) return DefaultThemeColor

    val colorsToPopulation = swatches.associate { it.rgb to it.population }
    val rankedColors = Score.score(colorsToPopulation)
    return if (rankedColors.isNotEmpty()) Color(rankedColors.first()) else DefaultThemeColor
}

fun Bitmap.extractGradientColors(fallback: Color = DefaultThemeColor): List<Color> {
    val palette = Palette.from(this).maximumColorCount(16).generate()
    val colors = mutableListOf<Color>()

    palette.vibrantSwatch?.let { colors.add(Color(it.rgb)) }
    palette.darkVibrantSwatch?.let { colors.add(Color(it.rgb)) }
    palette.mutedSwatch?.let { colors.add(Color(it.rgb)) }
    palette.dominantSwatch?.let { colors.add(Color(it.rgb)) }

    val result = colors.distinct().take(3).toMutableList()
    while (result.size < 3) {
        result.add(fallback)
    }
    return result
}


val ColorSaver =
    object : Saver<Color, Int> {
        override fun restore(value: Int): Color = Color(value)

        override fun SaverScope.save(value: Color): Int = value.toArgb()
    }
