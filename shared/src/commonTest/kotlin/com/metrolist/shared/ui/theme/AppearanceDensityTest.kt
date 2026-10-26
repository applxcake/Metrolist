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

    @Test
    fun smallScreensScaleTowardTheCompactBaseline() {
        assertEquals(3f, appearanceDensity(Density(3f), 360f, false, 1f).density)
        assertEquals(3f, appearanceDensity(Density(3f), 0f, false, 1f).density)
        assertEquals(3f * 320f / 360f, appearanceDensity(Density(3f), 320f, false, 1f).density, 0.0001f)
        assertEquals(3f * 0.85f, appearanceDensity(Density(3f), 240f, false, 1f).density, 0.0001f)
    }
}
