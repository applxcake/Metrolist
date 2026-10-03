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
    val userScale = userDensityScale.takeIf { it.isFinite() && it > 0f } ?: 1f
    return Density(systemDensity.density * landscapeScale * userScale, systemDensity.fontScale)
}
