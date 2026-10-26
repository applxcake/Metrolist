package com.metrolist.shared.ui.theme

import androidx.compose.ui.unit.Density

fun appearanceDensity(
    systemDensity: Density,
    smallestDimensionDp: Float,
    enableLandscapeScaling: Boolean,
    userDensityScale: Float,
): Density {
    val landscapeScale =
        if (enableLandscapeScaling) {
            when {
                smallestDimensionDp >= 840f -> 1.15f
                smallestDimensionDp >= 720f -> 1.1f
                smallestDimensionDp >= 600f -> 1.05f
                else -> 1f
            }
        } else {
            1f
        }
    // Layouts are tuned for 360dp phones; narrower windows render as if they were that wide.
    val smallScreenScale =
        if (smallestDimensionDp > 0f) {
            (smallestDimensionDp / COMPACT_BASELINE_DP).coerceIn(MIN_SMALL_SCREEN_SCALE, 1f)
        } else {
            1f
        }
    val userScale = userDensityScale.takeIf { it.isFinite() && it > 0f } ?: 1f
    return Density(systemDensity.density * landscapeScale * smallScreenScale * userScale, systemDensity.fontScale)
}

private const val COMPACT_BASELINE_DP = 360f
private const val MIN_SMALL_SCREEN_SCALE = 0.85f
