/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.theme

import androidx.compose.animation.core.spring
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import com.materialkolor.ktx.animateColorScheme

val DefaultThemeColor = Color(0xFF6750A4)

fun parseThemeSeedColor(value: Long): Color {
    if (value == 0L) return DefaultThemeColor
    val ulong = value.toULong()
    return try {
        val color =
            if (value in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong() || ulong <= 0xFFFFFFFFUL) {
                Color(color = 0xFF000000L or (value and 0xFFFFFFL))
            } else {
                val c = Color(value = ulong)
                if (c.red.isNaN() || c.green.isNaN() || c.blue.isNaN()) {
                    Color(color = 0xFF000000L or (value and 0xFFFFFFL))
                } else {
                    c
                }
            }
        if (color.red.isNaN() || color.green.isNaN() || color.blue.isNaN()) {
            DefaultThemeColor
        } else {
            color
        }
    } catch (_: Exception) {
        DefaultThemeColor
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MetrolistTheme(
    seedColor: Color = DefaultThemeColor,
    darkTheme: Boolean = false,
    pureBlack: Boolean = false,
    content: @Composable () -> Unit,
) {
    val baseColorScheme = rememberDynamicColorScheme(seedColor, darkTheme)

    val colorScheme =
        remember(baseColorScheme, pureBlack, darkTheme) {
            if (darkTheme && pureBlack) {
                baseColorScheme.pureBlack()
            } else {
                baseColorScheme
            }
        }

    val animatedColorScheme = animateColorScheme(colorScheme = colorScheme)

    MaterialExpressiveTheme(
        colorScheme = animatedColorScheme,
        typography = MetrolistTypography(),
        shapes = MetrolistShapes,
        motionScheme = MotionScheme.expressive(),
        content = content,
    )
}

// Platform-specific implementations
@Composable
expect fun rememberDynamicColorScheme(
    seedColor: Color,
    isDark: Boolean,
): ColorScheme

fun ColorScheme.pureBlack() =
    copy(
        surface = Color.Black,
        background = Color.Black,
        surfaceContainer = Color.Black,
        surfaceContainerHigh = Color.Black,
        surfaceContainerLow = Color.Black,
        surfaceContainerLowest = Color.Black,
        surfaceContainerHighest = Color.Black,
        surfaceVariant = Color.Black,
    )

// Unified ThemeColorExtractor that works on both platforms
expect class ThemeColorExtractor() {
    fun extractSeedColor(image: Any): Color

    fun extractGradientColors(
        image: Any,
        fallback: Color = DefaultThemeColor,
    ): List<Color>

    fun isArtworkBright(image: Any): Boolean
}

// Common color utilities that don't depend on platform
fun Color.toHsv(): FloatArray {
    val r = red
    val g = green
    val b = blue
    val max = maxOf(r, maxOf(g, b))
    val min = minOf(r, minOf(g, b))
    val d = max - min
    val h =
        when (max) {
            min -> 0f
            r -> (g - b) / d + (if (g < b) 6 else 0)
            g -> (b - r) / d + 2
            else -> (r - g) / d + 4
        }
    val s = if (max == 0f) 0f else d / max

    val normalizedH = (h * 60f + 360f) % 360f
    return floatArrayOf(normalizedH, s, max)
}

fun getGradientColors(accentColor: Color): List<Color> {
    val hsv = accentColor.toHsv()
    val c1 = Color.hsv(hsv[0], hsv[1].coerceAtLeast(0.7f), 0.4f)
    val c2 = Color.hsv((hsv[0] + 30f) % 360f, hsv[1].coerceIn(0.4f, 0.6f), 0.2f)
    val c3 = Color.hsv((hsv[0] - 30f + 360f) % 360f, hsv[1].coerceIn(0.3f, 0.5f), 0.1f)
    return listOf(c1, c2, c3, Color.Black)
}
