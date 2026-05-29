/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.theme

import androidx.compose.ui.graphics.Color

// Material 3 Expressive Fallback Palette
// Primary: Teal (0xFF4ECDC4)
// Secondary: Sage (0xFF96E6A1)
// Tertiary: Orange (0xFFFFB347)

object MetrolistColors {
    // Primary
    val PrimaryTeal = Color(0xFF4ECDC4)
    val PrimaryTealDark = Color(0xFF006B66)
    val PrimaryTealLight = Color(0xFF70EFDE)

    // Secondary
    val SecondarySage = Color(0xFF96E6A1)
    val SecondarySageDark = Color(0xFF4CAF50)
    val SecondarySageLight = Color(0xFFB9F6CA)

    // Tertiary
    val TertiaryOrange = Color(0xFFFFB347)
    val TertiaryOrangeDark = Color(0xFFE65100)
    val TertiaryOrangeLight = Color(0xFFFFD180)

    // Background
    val BackgroundDark = Color(0xFF0A0A0A)
    val BackgroundLight = Color(0xFFFFFFFF)

    // Surface
    val SurfaceDark = Color(0xFF121212)
    val SurfaceLight = Color(0xFFFEFEFE)
    val SurfaceVariantDark = Color(0xFF1E1E1E)
    val SurfaceVariantLight = Color(0xFFF3F3F3)

    // Extended colors for player
    val PlayerBackgroundDark = Color(0xFF000000)
    val PlayerBackgroundLight = Color(0xFFFFFFFF)
    val OverlayDark = Color(0x66000000)
    val OverlayLight = Color(0x66FFFFFF)

    // Error
    val ErrorContainer = Color(0xFFFFE5E5)
    val ErrorContainerDark = Color(0xFF5C1D1D)
    val OnErrorContainer = Color(0xFF5C1D1D)
    val OnErrorContainerDark = Color(0xFFFFE5E5)
}

// Extended color scheme for additional custom colors
@Suppress("unused")
data class ExtendedColors(
    val playerBackground: Color,
    val overlay: Color,
    val accent: Color,
    val isDark: Boolean,
)
