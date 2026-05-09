/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.materialkolor.PaletteStyle
import com.materialkolor.rememberDynamicColorScheme
import com.metrolist.shared.ui.theme.DefaultThemeColor
import com.metrolist.composeApp.state.AppState
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.theme.MetrolistTypography
import com.metrolist.shared.ui.theme.MetrolistShapes
import com.metrolist.shared.ui.theme.pureBlack
import com.metrolist.shared.ui.theme.MetrolistTheme as SharedMetrolistTheme
import com.metrolist.shared.ui.theme.ThemeColorExtractor
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo

@Composable
fun InterFontFamily(): FontFamily =
    FontFamily(
        androidx.compose.ui.text.platform
            .Font("font/Inter-Regular.ttf", FontWeight.Normal),
        androidx.compose.ui.text.platform
            .Font("font/Inter-Bold.ttf", FontWeight.Bold),
    )

@Composable
fun AppTypography(): Typography {
    val inter = InterFontFamily()
    val sharedTypography = MetrolistTypography()
    return Typography(
        displayLarge = sharedTypography.displayLarge.copy(fontFamily = inter),
        displayMedium = sharedTypography.displayMedium.copy(fontFamily = inter),
        displaySmall = sharedTypography.displaySmall.copy(fontFamily = inter),
        headlineLarge = sharedTypography.headlineLarge.copy(fontFamily = inter),
        headlineMedium = sharedTypography.headlineMedium.copy(fontFamily = inter),
        headlineSmall = sharedTypography.headlineSmall.copy(fontFamily = inter),
        titleLarge = sharedTypography.titleLarge.copy(fontFamily = inter),
        titleMedium = sharedTypography.titleMedium.copy(fontFamily = inter),
        titleSmall = sharedTypography.titleSmall.copy(fontFamily = inter),
        bodyLarge = sharedTypography.bodyLarge.copy(fontFamily = inter),
        bodyMedium = sharedTypography.bodyMedium.copy(fontFamily = inter),
        bodySmall = sharedTypography.bodySmall.copy(fontFamily = inter),
        labelLarge = sharedTypography.labelLarge.copy(fontFamily = inter),
        labelMedium = sharedTypography.labelMedium.copy(fontFamily = inter),
        labelSmall = sharedTypography.labelSmall.copy(fontFamily = inter),
    )
}

fun Color.toHsv(): FloatArray {
    val r = red
    val g = green
    val b = blue
    val max = maxOf(r, maxOf(g, b))
    val min = minOf(r, minOf(g, b))
    val d = max - min
    val h =
        when {
            max == min -> 0f
            max == r -> (g - b) / d + (if (g < b) 6 else 0)
            max == g -> (b - r) / d + 2
            else -> (r - g) / d + 4
        }
    val s = if (max == 0f) 0f else d / max
    val v = max

    val normalizedH = (h * 60f + 360f) % 360f
    return floatArrayOf(normalizedH, s, v)
}

@Composable
fun MetrolistTheme(
    seedColor: Color = DefaultThemeColor,
    pureBlack: Boolean = Settings.shared.pureBlack,
    content: @Composable () -> Unit,
) {
    val isDark = Settings.shared.getCurrentThemeIsDark()

    SharedMetrolistTheme(
        seedColor = seedColor,
        darkTheme = isDark,
        pureBlack = pureBlack,
        content = content,
    )
}

// Re-export shared ThemeColorExtractor for desktop compatibility
typealias DesktopThemeColorExtractor = ThemeColorExtractor
