/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.theme

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.score.Score
import com.metrolist.android.LocalIsTv
import com.metrolist.android.utils.isAndroidTv
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.ThemePaletteStyle
import com.metrolist.shared.ui.components.FocusOutlineProvider
import com.metrolist.shared.ui.theme.DefaultThemeColor
import com.metrolist.shared.ui.theme.MetrolistShapes
import com.metrolist.shared.ui.theme.pureBlack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
    val isTv = remember(context) { context.isAndroidTv() }
    val paletteStyle = Settings.shared.themePaletteStyle.toMaterialKolorStyle()

    // Determine if system dynamic colors should be used (Android S+ and dynamicColor enabled)
    val useSystemDynamicColor = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    // Select the appropriate color scheme generation method
    val baseColorScheme =
        if (useSystemDynamicColor) {
            // Use standard Material 3 dynamic color functions for system wallpaper colors
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            val generateScheme = {
                dynamicColorScheme(
                    seedColor = themeColor,
                    isDark = darkTheme,
                    specVersion = ColorSpec.SpecVersion.SPEC_2025,
                    style = paletteStyle,
                )
            }
            // Keep the current palette during artwork changes, but never mix light and dark roles.
            key(darkTheme) {
                val scheme by produceState(
                    initialValue = remember { generateScheme() },
                    key1 = themeColor,
                    key2 = paletteStyle,
                ) {
                    value = withContext(Dispatchers.Default) { generateScheme() }
                }
                scheme
            }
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
    ) {
        CompositionLocalProvider(LocalIsTv provides isTv) {
            FocusOutlineProvider(enabled = isTv, content = content)
        }
    }
}

private fun ThemePaletteStyle.toMaterialKolorStyle(): PaletteStyle =
    when (this) {
        ThemePaletteStyle.TONAL_SPOT -> PaletteStyle.TonalSpot
        ThemePaletteStyle.VIBRANT -> PaletteStyle.Vibrant
        ThemePaletteStyle.EXPRESSIVE -> PaletteStyle.Expressive
        ThemePaletteStyle.RAINBOW -> PaletteStyle.Rainbow
        ThemePaletteStyle.FRUIT_SALAD -> PaletteStyle.FruitSalad
        ThemePaletteStyle.MONOCHROME -> PaletteStyle.Monochrome
        ThemePaletteStyle.NEUTRAL -> PaletteStyle.Neutral
    }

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
