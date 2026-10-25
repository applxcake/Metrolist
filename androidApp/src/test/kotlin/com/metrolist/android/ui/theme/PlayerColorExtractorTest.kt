package com.metrolist.android.ui.theme

import androidx.compose.ui.graphics.Color
import com.metrolist.shared.ui.theme.toHsv
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class PlayerColorExtractorTest {
    @Test
    fun scalarColorPredicateMatchesPreviousHsvPolicy() {
        val random = Random(42)
        repeat(20_000) {
            val argb = random.nextInt()
            val hsv = Color(argb).toHsv()
            val lightness = hsv[2] * (1f - hsv[1] / 2f)
            val saturation = hsv[2] * hsv[1] / (1f - abs(2f * lightness - 1f))
            val expected = lightness > 0.05f && lightness < 0.95f && (hsv[0] !in 10f..37f || saturation > 0.82f)
            assertEquals(expected, PlayerColorExtractor.isAllowedColor(argb))
        }
    }

    private val channelTolerance = 0.5f / 255f + 0.00001f
    private val fallback = Color(0xFF6750A4)

    @Test
    fun dominantTracksPopulationWhileGradientCanPreferVibrancy() {
        val muted = 0xFF808080.toInt()
        val vibrant = 0xFF2244CC.toInt()
        val colors = PlayerColorExtractor.extractColors(IntArray(100) { if (it < 60) muted else vibrant }, fallback)
        assertEquals(Color(muted), colors.dominant)
        val hsv = colors.gradient.first().toHsv()
        assertEquals(Color(vibrant).toHsv()[0], hsv[0], 0.2f)
        assertEquals(1f, hsv[1], channelTolerance)
        assertEquals(0.72f, hsv[2], channelTolerance)
        assertGradient(colors.gradient)
    }

    @Test
    fun excludedAndTransparentPixelsUseCallerFallback() {
        listOf(
            intArrayOf(),
            intArrayOf(0xFFFF0000.toInt() and 0x00FFFFFF, 0x7F0000FF),
            intArrayOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFFAA9988.toInt()),
        ).forEach { pixels ->
            val colors = PlayerColorExtractor.extractColors(pixels, fallback)
            assertEquals(fallback, colors.dominant)
            assertEquals(fallback.toHsv()[0], colors.gradient.first().toHsv()[0], 0.2f)
            assertGradient(colors.gradient)
        }
    }

    @Test
    fun transparencyDoesNotDisplaceVisibleArtwork() {
        val visible = 0xFF2244CC.toInt()
        val pixels = IntArray(100) { if (it < 90) 0x0000FF00 else visible }
        assertEquals(Color(visible), PlayerColorExtractor.extractColors(pixels, fallback).dominant)
        assertEquals(Color(visible), PlayerColorExtractor.extractColors(intArrayOf(0x802244CC.toInt()), fallback).dominant)
    }

    @Test
    fun grayscaleStaysNeutralAndBrightnessIsBounded() {
        listOf(0xFF181818, 0xFF888888, 0xFFEEEEEE).forEach { argb ->
            val colors = PlayerColorExtractor.extractColors(intArrayOf(argb.toInt()), fallback)
            assertEquals(Color(argb), colors.dominant)
            val primary = colors.gradient.first()
            assertEquals(primary.red, primary.green, channelTolerance)
            assertEquals(primary.green, primary.blue, channelTolerance)
            assertTrue(primary.toHsv()[2] in (0.4f - channelTolerance)..(0.85f + channelTolerance))
            assertGradient(colors.gradient)
        }
    }

    private fun assertGradient(gradient: List<Color>) {
        assertEquals(3, gradient.size)
        assertEquals(gradient[0].red * 0.6f, gradient[1].red, channelTolerance)
        assertEquals(gradient[0].green * 0.6f, gradient[1].green, channelTolerance)
        assertEquals(gradient[0].blue * 0.6f, gradient[1].blue, channelTolerance)
        assertEquals(Color.Black, gradient[2])
    }
}
