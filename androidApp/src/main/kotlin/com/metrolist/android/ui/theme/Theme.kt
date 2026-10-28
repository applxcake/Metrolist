/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.theme

import android.app.UiModeManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.colorResource
import androidx.core.view.WindowCompat
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.hct.Hct
import com.materialkolor.ktx.DynamicScheme
import com.materialkolor.ktx.toColor
import com.materialkolor.palettes.TonalPalette
import com.metrolist.android.extensions.findActivity
import com.metrolist.android.utils.isAndroidTv
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.ThemePaletteStyle
import com.metrolist.shared.ui.LocalIsTv
import com.metrolist.shared.ui.components.FocusOutlineProvider
import com.metrolist.shared.ui.theme.DefaultThemeColor
import com.metrolist.shared.ui.theme.MetrolistShapes
import com.metrolist.shared.ui.theme.ThemeColorExtractor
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
    val view = LocalView.current
    val lightStatusBars = !darkTheme && SystemBarAppearance.imageOwners == 0
    SideEffect {
        context.findActivity()?.window?.let { window ->
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = lightStatusBars
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
    val isTv = remember(context) { context.isAndroidTv() }
    val paletteStyle = Settings.shared.themePaletteStyle.toMaterialKolorStyle()

    // Determine if system dynamic colors should be used (Android S+ and dynamicColor enabled)
    val useSystemDynamicColor = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val contrast = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) rememberSystemContrast(context) else 0f

    // Select the appropriate color scheme generation method
    val baseColorScheme =
        if (useSystemDynamicColor) {
            val configuration = LocalConfiguration.current
            val wallpaperSeed = colorResource(android.R.color.system_accent1_500)
            remember(context, configuration, darkTheme, contrast, paletteStyle, wallpaperSeed) {
                val systemScheme = systemDynamicColorScheme(context, darkTheme)
                // Tonal Spot is Android's own style, so keep the exact system roles for it.
                if (paletteStyle == PaletteStyle.TonalSpot) {
                    systemScheme
                } else {
                    wallpaperColorScheme(wallpaperSeed, darkTheme, paletteStyle, contrast, systemScheme)
                }
            }
        } else {
            val generateScheme = {
                artworkColorScheme(themeColor, darkTheme, paletteStyle, contrast)
            }
            // Keep the current palette during artwork changes, but never mix light and dark roles.
            key(darkTheme, contrast) {
                val initial = remember { (themeColor to paletteStyle) to generateScheme() }
                val scheme by produceState(
                    initialValue = initial.second,
                    key1 = themeColor,
                    key2 = paletteStyle,
                ) {
                    value =
                        if (initial.first == (themeColor to paletteStyle)) {
                            initial.second
                        } else {
                            withContext(Dispatchers.Default) { generateScheme() }
                        }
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

@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
@Composable
private fun rememberSystemContrast(context: Context): Float {
    val modeManager = remember(context) { context.getSystemService(UiModeManager::class.java) }
    var contrast by remember(modeManager) { mutableFloatStateOf(modeManager.contrast) }
    DisposableEffect(modeManager) {
        val listener = UiModeManager.ContrastChangeListener { contrast = it }
        modeManager.addContrastChangeListener(context.mainExecutor, listener)
        contrast = modeManager.contrast
        onDispose { modeManager.removeContrastChangeListener(listener) }
    }
    return contrast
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

fun Bitmap.extractThemeColor(): Color = ThemeColorExtractor().extractSeedColor(this)

internal fun artworkColorScheme(
    seedColor: Color,
    darkTheme: Boolean,
    paletteStyle: PaletteStyle,
    contrast: Float,
): ColorScheme {
    val scheme =
        dynamicColorScheme(
            seedColor = seedColor,
            isDark = darkTheme,
            style = paletteStyle,
            contrastLevel = contrast.toDouble(),
            specVersion = ColorSpec.SpecVersion.SPEC_2025,
        )
    val defaults =
        DynamicScheme(
            seedColor = seedColor,
            isDark = darkTheme,
            style = paletteStyle,
            contrastLevel = contrast.toDouble(),
            specVersion = ColorSpec.SpecVersion.SPEC_2025,
        )
    if (defaults.neutralPalette.chroma <= MAX_NEUTRAL_CHROMA && defaults.neutralVariantPalette.chroma <= MAX_NEUTRAL_VARIANT_CHROMA) {
        return scheme
    }
    // Cap surface tint at Tonal Spot levels; Vibrant and Expressive otherwise tint backgrounds almost like accents.
    // Only neutral roles are taken from it because palette overrides also shift the style's accent roles.
    val calm =
        dynamicColorScheme(
            seedColor = seedColor,
            isDark = darkTheme,
            neutral = defaults.neutralPalette.withMaxChroma(MAX_NEUTRAL_CHROMA),
            neutralVariant = defaults.neutralVariantPalette.withMaxChroma(MAX_NEUTRAL_VARIANT_CHROMA),
            style = paletteStyle,
            contrastLevel = contrast.toDouble(),
            specVersion = ColorSpec.SpecVersion.SPEC_2025,
        )
    return scheme.withNeutralRolesFrom(calm)
}

internal fun wallpaperColorScheme(
    seedColor: Color,
    darkTheme: Boolean,
    paletteStyle: PaletteStyle,
    contrast: Float,
    systemScheme: ColorScheme,
): ColorScheme =
    dynamicColorScheme(
        seedColor = seedColor,
        isDark = darkTheme,
        style = paletteStyle,
        contrastLevel = contrast.toDouble(),
        specVersion = ColorSpec.SpecVersion.SPEC_2025,
    ).withNeutralRolesFrom(systemScheme)

private fun ColorScheme.withNeutralRolesFrom(source: ColorScheme): ColorScheme =
    copy(
        background = source.background,
        onBackground = source.onBackground,
        surface = source.surface,
        onSurface = source.onSurface,
        surfaceVariant = source.surfaceVariant,
        onSurfaceVariant = source.onSurfaceVariant,
        inverseSurface = source.inverseSurface,
        inverseOnSurface = source.inverseOnSurface,
        outline = source.outline,
        outlineVariant = source.outlineVariant,
        surfaceBright = source.surfaceBright,
        surfaceDim = source.surfaceDim,
        surfaceContainerLowest = source.surfaceContainerLowest,
        surfaceContainerLow = source.surfaceContainerLow,
        surfaceContainer = source.surfaceContainer,
        surfaceContainerHigh = source.surfaceContainerHigh,
        surfaceContainerHighest = source.surfaceContainerHighest,
    )

private const val MAX_NEUTRAL_CHROMA = 5.0
private const val MAX_NEUTRAL_VARIANT_CHROMA = 8.5

private fun TonalPalette.withMaxChroma(max: Double): Color = Hct.from(hue, minOf(chroma, max), 50.0).toColor()

// Headers can overlap during navigation transitions.
internal object SystemBarAppearance {
    var imageOwners by mutableIntStateOf(0)
}
