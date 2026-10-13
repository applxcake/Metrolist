/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.theme

import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Builds the color scheme from the device wallpaper (Material You / dynamic colors).
 *
 * On Android 14+ the platform publishes the already-resolved Material 3 roles
 * (`android.R.color.system_primary_light`, `system_surface_container_dark`, ...), computed by the OS
 * with the scheme variant and spec the user picked in the wallpaper settings. Reading those roles
 * directly gives the exact colors the system and Google apps show.
 *
 * `dynamicLightColorScheme` / `dynamicDarkColorScheme` instead re-derive the roles from the raw tonal
 * palettes (`system_accent1_*`, `system_neutral1_*`, ...) and approximate the in-between surface tones,
 * which is why they can drift from the system look. They remain the source on Android 12-13, where the
 * platform has no role resources, and the per-role fallback if a resource is ever missing.
 */
@RequiresApi(Build.VERSION_CODES.S)
internal fun systemDynamicColorScheme(
    context: Context,
    darkTheme: Boolean,
): ColorScheme {
    val base = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return base

    val suffix = if (darkTheme) "dark" else "light"

    // Looked up by name so one missing role degrades to the Compose value instead of breaking the theme.
    fun role(
        name: String,
        fallback: Color,
    ): Color {
        val id = context.resources.getIdentifier("system_${name}_$suffix", "color", "android")
        return if (id == 0) fallback else Color(context.resources.getColor(id, context.theme))
    }

    val primary = role("primary", base.primary)
    return base.copy(
        primary = primary,
        onPrimary = role("on_primary", base.onPrimary),
        primaryContainer = role("primary_container", base.primaryContainer),
        onPrimaryContainer = role("on_primary_container", base.onPrimaryContainer),
        secondary = role("secondary", base.secondary),
        onSecondary = role("on_secondary", base.onSecondary),
        secondaryContainer = role("secondary_container", base.secondaryContainer),
        onSecondaryContainer = role("on_secondary_container", base.onSecondaryContainer),
        tertiary = role("tertiary", base.tertiary),
        onTertiary = role("on_tertiary", base.onTertiary),
        tertiaryContainer = role("tertiary_container", base.tertiaryContainer),
        onTertiaryContainer = role("on_tertiary_container", base.onTertiaryContainer),
        background = role("background", base.background),
        onBackground = role("on_background", base.onBackground),
        surface = role("surface", base.surface),
        onSurface = role("on_surface", base.onSurface),
        surfaceVariant = role("surface_variant", base.surfaceVariant),
        onSurfaceVariant = role("on_surface_variant", base.onSurfaceVariant),
        surfaceTint = primary,
        outline = role("outline", base.outline),
        outlineVariant = role("outline_variant", base.outlineVariant),
        error = role("error", base.error),
        onError = role("on_error", base.onError),
        errorContainer = role("error_container", base.errorContainer),
        onErrorContainer = role("on_error_container", base.onErrorContainer),
        surfaceBright = role("surface_bright", base.surfaceBright),
        surfaceDim = role("surface_dim", base.surfaceDim),
        surfaceContainerLowest = role("surface_container_lowest", base.surfaceContainerLowest),
        surfaceContainerLow = role("surface_container_low", base.surfaceContainerLow),
        surfaceContainer = role("surface_container", base.surfaceContainer),
        surfaceContainerHigh = role("surface_container_high", base.surfaceContainerHigh),
        surfaceContainerHighest = role("surface_container_highest", base.surfaceContainerHighest),
    )
}
