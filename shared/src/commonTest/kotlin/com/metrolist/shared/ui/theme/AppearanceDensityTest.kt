package com.metrolist.shared.ui.theme

import androidx.compose.ui.unit.Density
import kotlin.test.Test
import kotlin.test.assertEquals

class AppearanceDensityTest {
    @Test
    fun invalidRestoredScalesUseNativeDensity() {
        for (scale in listOf(0f, -1f, Float.NaN, Float.POSITIVE_INFINITY)) {
            val scaled = appearanceDensity(Density(3f, 1.3f), 400f, false, scale)
            assertEquals(3f, scaled.density)
            assertEquals(1.3f, scaled.fontScale)
        }
    }
}
