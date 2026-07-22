/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.theme

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.metrolist.shared.settings.FontOption
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.theme.DefaultThemeColor
import com.metrolist.shared.ui.theme.MetrolistTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import com.metrolist.shared.ui.theme.MetrolistTheme as SharedMetrolistTheme

private var resolvedSystemFontPath: String? = null

private fun isEmojiFont(path: String): Boolean {
    val name = File(path).name.lowercase()
    return name.contains("emoji") || name.contains("symbol") || name.contains("color")
}

private fun runFcMatch(vararg args: String): String? {
    return try {
        val command = mutableListOf("fc-match", "--format=%{file}")
        command.addAll(args)
        val process = ProcessBuilder(command).redirectErrorStream(true).start()
        if (!process.waitFor(2, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            return null
        }
        val output = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText().trim() }
        if (process.exitValue() == 0 && output.isNotBlank() && File(output).exists()) output else null
    } catch (_: Exception) {
        null
    }
}

private fun resolveSystemSansSerifPath(): String? {
    if (resolvedSystemFontPath != null) return resolvedSystemFontPath

    val candidates =
        listOf(
            "sans-serif:charset=0041",
            "sans-serif:lang=en",
            "sans-serif",
        )
    for (query in candidates) {
        val path = runFcMatch(query)
        if (path != null && !isEmojiFont(path)) {
            resolvedSystemFontPath = path
            return path
        }
    }

    return null
}

@Composable
private fun rememberSystemSansSerifPath(): String? {
    val fontPath by produceState(initialValue = resolvedSystemFontPath) {
        if (value == null) {
            val resolved = withContext(Dispatchers.IO) { resolveSystemSansSerifPath() }
            resolvedSystemFontPath = resolved
            value = resolved
        }
    }
    return fontPath
}

@Composable
fun AppFontFamily(): FontFamily =
    when (Settings.shared.appFont) {
        FontOption.INTER -> {
            FontFamily(
                androidx.compose.ui.text.platform
                    .Font("font/Inter-Regular.ttf", FontWeight.Normal),
                androidx.compose.ui.text.platform
                    .Font("font/Inter-Bold.ttf", FontWeight.Bold),
            )
        }

        FontOption.GOOGLE_SANS -> {
            FontFamily(
                androidx.compose.ui.text.platform
                    .Font("font/GoogleSans-Regular.ttf", FontWeight.Normal),
            )
        }

        FontOption.MAPLE_MONO -> {
            FontFamily(
                androidx.compose.ui.text.platform
                    .Font("font/MapleMono.ttf", FontWeight.Normal),
                androidx.compose.ui.text.platform
                    .Font("font/MapleMono.ttf", FontWeight.Bold),
            )
        }

        FontOption.SYSTEM -> {
            val fontPath = rememberSystemSansSerifPath()
            if (fontPath != null) {
                try {
                    val file = File(fontPath)
                    FontFamily(
                        androidx.compose.ui.text.platform
                            .Font(file, FontWeight.Normal),
                        androidx.compose.ui.text.platform
                            .Font(file, FontWeight.Bold),
                    )
                } catch (_: Exception) {
                    FontFamily.Default
                }
            } else {
                FontFamily.Default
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
        titleMedium = sharedTypography.titleMedium.copy(fontFamily = family, letterSpacing = 0.sp),
        titleSmall = sharedTypography.titleSmall.copy(fontFamily = family, letterSpacing = 0.sp),
        bodyLarge = sharedTypography.bodyLarge.copy(fontFamily = family, letterSpacing = 0.sp),
        bodyMedium = sharedTypography.bodyMedium.copy(fontFamily = family, letterSpacing = 0.sp),
        bodySmall = sharedTypography.bodySmall.copy(fontFamily = family, letterSpacing = 0.sp),
        labelLarge = sharedTypography.labelLarge.copy(fontFamily = family, letterSpacing = 0.sp),
        labelMedium = sharedTypography.labelMedium.copy(fontFamily = family, letterSpacing = 0.sp),
        labelSmall = sharedTypography.labelSmall.copy(fontFamily = family, letterSpacing = 0.sp),
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
        MaterialExpressiveTheme(
            colorScheme = MaterialTheme.colorScheme,
            shapes = MaterialTheme.shapes,
            typography = AppTypography(),
            motionScheme = MotionScheme.expressive(),
            content = content,
        )
    }
}
