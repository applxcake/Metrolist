package com.metrolist.shared.ui.theme

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class AppearanceDensityTest {
    @Test
    fun unchangedEffectiveScalesHaveValueEquality() {
        val original = appearanceDensity(Density(3f, 1.5f), 400f, false, 1f)
        val resized = appearanceDensity(Density(3f, 1.5f), 800f, false, Float.NaN)
        assertEquals(original, resized)
        assertEquals(original.hashCode(), resized.hashCode())
        assertEquals(
            appearanceDensity(Density(3f, 1.5f), 240f, false, 1f),
            appearanceDensity(Density(3f, 1.5f), 280f, false, 1f),
        )
        assertNotEquals(original, appearanceDensity(Density(3f, 1.5f), 400f, false, 1.1f))
        assertNotEquals(original, appearanceDensity(Density(3f, 2f), 400f, false, 1f))
        assertNotEquals(original, appearanceDensity(Density(3f, 1.5f), 320f, false, 1f))
    }

    @Test
    fun invalidRestoredScalesUseNativeDensity() {
        for (scale in listOf(0f, -1f, Float.NaN, Float.POSITIVE_INFINITY)) {
            val scaled = appearanceDensity(Density(3f, 1.3f), 400f, false, scale)
            assertEquals(3f, scaled.density)
            assertEquals(1.3f, scaled.fontScale)
        }
    }

    @Test
    fun compactScalingUsesContentWidthAndPreservesSystemTextSize() {
        val system = Density(3f, 1.5f)
        val landscape = appearanceDensity(system, 320f, false, 1f, availableWidthDp = 800f)
        assertEquals(system.density, landscape.density)
        assertEquals(system.fontScale, landscape.fontScale)
        val narrow = appearanceDensity(system, 320f, false, 1f, availableWidthDp = 288f)
        assertEquals(system.density * system.fontScale, narrow.density * narrow.fontScale, 0.0001f)
        assertEquals(3f * 0.85f, narrow.density, 0.0001f)
    }

    @Test
    fun compactScalingRetainsPlatformFontConversions() {
        val platform =
            object : Density {
                override val density = 3f
                override val fontScale = 1.5f

                override fun TextUnit.toDp(): Dp = (value * 1.2f).dp

                override fun Dp.toSp(): TextUnit = (value / 1.2f).sp
            }
        val scaled = appearanceDensity(platform, 320f, false, 1f)
        assertEquals(scaled, appearanceDensity(platform, 320f, false, 1f))
        assertNotEquals(scaled, appearanceDensity(Density(platform.density, platform.fontScale), 320f, false, 1f))
        assertEquals(with(platform) { 24.sp.toPx() }, with(scaled) { 24.sp.toPx() }, 0.0001f)
        assertEquals(
            24f,
            with(scaled) {
                24
                    .sp
                    .toDp()
                    .toSp()
                    .value
            },
            0.0001f,
        )
    }

    @Test
    fun smallScreensScaleTowardTheCompactBaseline() {
        assertEquals(3f, appearanceDensity(Density(3f), 360f, false, 1f).density)
        assertEquals(3f, appearanceDensity(Density(3f), 0f, false, 1f).density)
        assertEquals(3f * 320f / 360f, appearanceDensity(Density(3f), 320f, false, 1f).density, 0.0001f)
        assertEquals(3f * 0.85f, appearanceDensity(Density(3f), 240f, false, 1f).density, 0.0001f)
    }
}
