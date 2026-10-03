package com.metrolist.shared.ui.theme

import androidx.compose.ui.unit.Density
import kotlin.test.Test
import kotlin.test.assertEquals

class AppearanceDensityTest {
    @Test
    fun combinesLegacyThresholdsAndUserScaleWithoutChangingFontScale() {
        val system = Density(2f, 1.5f)
        for ((smallestDimension, multiplier) in listOf(
            599f to 1f,
            600f to 1.05f,
            719f to 1.05f,
            720f to 1.1f,
            839f to 1.1f,
            840f to 1.15f,
            1200f to 1.15f,
        )) {
            val scaled = appearanceDensity(system, smallestDimension, true, 0.85f)
            assertEquals(2f * multiplier * 0.85f, scaled.density, 0.0001f)
            assertEquals(1.5f, scaled.fontScale)
            assertEquals(1.7f, appearanceDensity(system, smallestDimension, false, 0.85f).density, 0.0001f)
        }
    }

    @Test
    fun invalidRestoredScalesUseNativeDensity() {
        for (scale in listOf(0f, -1f, Float.NaN, Float.POSITIVE_INFINITY)) {
            val scaled = appearanceDensity(Density(3f, 1.3f), 400f, false, scale)
            assertEquals(3f, scaled.density)
            assertEquals(1.3f, scaled.fontScale)
        }
    }
}
