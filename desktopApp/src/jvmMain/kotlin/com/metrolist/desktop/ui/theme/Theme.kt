/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.metrolist.shared.ui.theme.DefaultThemeColor
import com.metrolist.shared.settings.FontOption
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.theme.MetrolistTypography
import com.metrolist.shared.ui.theme.MetrolistTheme as SharedMetrolistTheme
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader

private var resolvedSystemFontPath: String? = null

private fun resolveSystemSansSerifPath(): String? {
    if (resolvedSystemFontPath != null) return resolvedSystemFontPath

    try {
        val process =
            ProcessBuilder("fc-match", "--format=%{file}", "sans-serif")
                .redirectErrorStream(true)
                .start()
        val reader = BufferedReader(InputStreamReader(process.inputStream))
        val output = reader.readText().trim()
        reader.close()
        val exitCode = process.waitFor()
        if (exitCode == 0 && output.isNotBlank() && File(output).exists()) {
            resolvedSystemFontPath = output
            return output
        }
    } catch (_: Exception) {}

    return null
}

@Composable
fun AppFontFamily(): FontFamily {
    return when (Settings.shared.appFont) {
        FontOption.INTER -> FontFamily(
            androidx.compose.ui.text.platform.Font("font/Inter-Regular.ttf", FontWeight.Normal),
            androidx.compose.ui.text.platform.Font("font/Inter-Bold.ttf", FontWeight.Bold),
        )
        FontOption.GOOGLE_SANS -> FontFamily(
            androidx.compose.ui.text.platform.Font("font/GoogleSans-Regular.ttf", FontWeight.Normal),
        )
        FontOption.MAPLE_MONO -> FontFamily(
            androidx.compose.ui.text.platform.Font("font/MapleMono.ttf", FontWeight.Normal),
            androidx.compose.ui.text.platform.Font("font/MapleMono.ttf", FontWeight.Bold),
        )
        FontOption.SYSTEM -> {
            val fontPath = resolveSystemSansSerifPath()
            if (fontPath != null) {
                try {
                    val file = File(fontPath)
                    FontFamily(
                        androidx.compose.ui.text.platform.Font(file, FontWeight.Normal),
                        androidx.compose.ui.text.platform.Font(file, FontWeight.Bold),
                    )
                } catch (_: Exception) {
                    FontFamily.Default
                }
            } else {
                FontFamily.Default
            }
        }
    }
}

@Composable
fun AppTypography(): Typography {
    val family = AppFontFamily()
    val sharedTypography = MetrolistTypography()
    return Typography(
        displayLarge = sharedTypography.displayLarge.copy(fontFamily = family),
        displayMedium = sharedTypography.displayMedium.copy(fontFamily = family),
        displaySmall = sharedTypography.displaySmall.copy(fontFamily = family),
        headlineLarge = sharedTypography.headlineLarge.copy(fontFamily = family),
        headlineMedium = sharedTypography.headlineMedium.copy(fontFamily = family),
        headlineSmall = sharedTypography.headlineSmall.copy(fontFamily = family),
        titleLarge = sharedTypography.titleLarge.copy(fontFamily = family),
        titleMedium = sharedTypography.titleMedium.copy(fontFamily = family),
        titleSmall = sharedTypography.titleSmall.copy(fontFamily = family),
        bodyLarge = sharedTypography.bodyLarge.copy(fontFamily = family),
        bodyMedium = sharedTypography.bodyMedium.copy(fontFamily = family),
        bodySmall = sharedTypography.bodySmall.copy(fontFamily = family),
        labelLarge = sharedTypography.labelLarge.copy(fontFamily = family),
        labelMedium = sharedTypography.labelMedium.copy(fontFamily = family),
        labelSmall = sharedTypography.labelSmall.copy(fontFamily = family),
    )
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
    ) {
        MaterialTheme(
            colorScheme = MaterialTheme.colorScheme,
            shapes = MaterialTheme.shapes,
            typography = AppTypography(),
            content = content,
        )
    }
}

