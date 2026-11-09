package com.metrolist.shared.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min

// Material's on-roles target WCAG 4.5:1 for text and 3:1 for controls; the margin keeps rounding and
// contrast-level variants of valid palettes from being rejected.
private const val MIN_TEXT_CONTRAST = 4.0
private const val MIN_CONTROL_CONTRAST = 2.5

/**
 * Whether text and primary controls stay visible. OEM role resources can be stale or swapped between light and dark,
 * and a damaged seed can produce a degenerate palette; either shows up here as invisible headers, labels and switches.
 */
fun ColorScheme.isLegible(isDark: Boolean): Boolean {
    val roles =
        listOf(
            primary,
            onPrimary,
            primaryContainer,
            onPrimaryContainer,
            secondaryContainer,
            onSecondaryContainer,
            background,
            onBackground,
            surface,
            onSurface,
            onSurfaceVariant,
            surfaceContainerHighest,
        )
    if (roles.any { !it.isOpaqueAndFinite() }) return false
    return (surface.luminance() < onSurface.luminance()) == isDark &&
        contrastRatio(onSurface, surface) >= MIN_TEXT_CONTRAST &&
        contrastRatio(onBackground, background) >= MIN_TEXT_CONTRAST &&
        contrastRatio(onSurface, surfaceContainerHighest) >= MIN_TEXT_CONTRAST &&
        contrastRatio(onPrimary, primary) >= MIN_TEXT_CONTRAST &&
        contrastRatio(onPrimaryContainer, primaryContainer) >= MIN_TEXT_CONTRAST &&
        contrastRatio(onSecondaryContainer, secondaryContainer) >= MIN_TEXT_CONTRAST &&
        contrastRatio(onSurfaceVariant, surface) >= MIN_CONTROL_CONTRAST &&
        contrastRatio(primary, surface) >= MIN_CONTROL_CONTRAST
}

/** This scheme when it is legible, otherwise [fallback]'s. */
inline fun ColorScheme.orIfIllegible(
    isDark: Boolean,
    fallback: () -> ColorScheme,
): ColorScheme = if (isLegible(isDark)) this else fallback()

internal fun contrastRatio(
    first: Color,
    second: Color,
): Double {
    val a = first.luminance().toDouble()
    val b = second.luminance().toDouble()
    return (max(a, b) + 0.05) / (min(a, b) + 0.05)
}

internal fun Color.isOpaqueAndFinite(): Boolean = alpha >= 1f && red.isFinite() && green.isFinite() && blue.isFinite()
