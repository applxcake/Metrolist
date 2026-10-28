package com.metrolist.android.ui.theme

internal data class ThemeColorPolicy(
    val useSystemDynamicColors: Boolean,
    val useSongArtworkColors: Boolean,
)

internal fun resolveThemeColorPolicy(
    materialYouEnabled: Boolean,
    songArtworkColorsEnabled: Boolean,
    supportsSystemDynamicColors: Boolean,
    hasCustomThemeColor: Boolean,
): ThemeColorPolicy =
    ThemeColorPolicy(
        useSystemDynamicColors = materialYouEnabled && !songArtworkColorsEnabled && supportsSystemDynamicColors && !hasCustomThemeColor,
        useSongArtworkColors = materialYouEnabled && songArtworkColorsEnabled,
    )
