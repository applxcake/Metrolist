/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.theme

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import com.materialkolor.quantize.QuantizerCelebi
import com.metrolist.shared.ui.theme.toHsv
import com.metrolist.shared.viewmodels.PlayerArtworkColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sqrt

object PlayerColorExtractor {
    suspend fun extractColors(
        bitmap: Bitmap,
        fallbackColor: Color,
    ): PlayerArtworkColors =
        withContext(Dispatchers.Default) {
            // Bound quantization work even when an image loader returns a larger cached bitmap.
            val scale = sqrt(10_000.0 / (bitmap.width.toDouble() * bitmap.height)).coerceAtMost(1.0)
            val source =
                if (scale < 1.0) {
                    Bitmap.createScaledBitmap(bitmap, ceil(bitmap.width * scale).toInt(), ceil(bitmap.height * scale).toInt(), false)
                } else {
                    bitmap
                }
            try {
                val pixels = IntArray(source.width * source.height)
                source.getPixels(pixels, 0, source.width, 0, 0, source.width, source.height)
                extractColors(pixels, fallbackColor)
            } finally {
                if (source !== bitmap) source.recycle()
            }
        }

    internal fun extractColors(
        pixels: IntArray,
        fallbackColor: Color,
    ): PlayerArtworkColors {
        val opaque =
            pixels
                .filter { it ushr 24 >= 128 && isAllowedColor(it) }
                .map { it or 0xFF000000.toInt() }
                .toIntArray()
        val colors =
            if (opaque.isEmpty()) {
                emptyMap()
            } else {
                QuantizerCelebi.quantize(opaque, 8).filterKeys(::isAllowedColor)
            }
        val dominant = colors.maxByOrNull { it.value }?.key?.let(::Color) ?: fallbackColor
        val best = colors.maxByOrNull { (argb, population) -> calculateColorWeight(argb, population) }?.key?.let(::Color)
        val hsv = best?.toHsv()
        val vibrant = hsv != null && hsv[1] > 0.25f && hsv[2] > 0.2f && hsv[2] < 0.9f
        val primary = enhanceColorVividness(if (vibrant) best else dominant, if (vibrant) 1.3f else 1.1f)
        return PlayerArtworkColors(
            dominant = dominant,
            gradient =
                listOf(
                    primary,
                    primary.copy(red = primary.red * 0.6f, green = primary.green * 0.6f, blue = primary.blue * 0.6f),
                    Color.Black,
                ),
        )
    }

    // Retain the previous extractor's near-black, near-white and low-saturation red exclusions.
    private fun isAllowedColor(argb: Int): Boolean {
        val hsv = Color(argb).toHsv()
        val lightness = hsv[2] * (1f - hsv[1] / 2f)
        if (lightness <= 0.05f || lightness >= 0.95f) return false
        val saturation = hsv[2] * hsv[1] / (1f - abs(2f * lightness - 1f))
        return hsv[0] !in 10f..37f || saturation > 0.82f
    }

    private fun calculateColorWeight(
        argb: Int,
        population: Int,
    ): Float {
        val hsv = Color(argb).toHsv()
        val vibrancyBonus =
            if (hsv[1] > 0.3f && hsv[2] > 0.3f) {
                1.5f
            } else {
                1f
            }
        return population * vibrancyBonus * (hsv[1] + hsv[2])
    }

    private fun enhanceColorVividness(
        color: Color,
        saturationFactor: Float,
    ): Color {
        val hsv = color.toHsv()
        return Color.hsv(hsv[0], (hsv[1] * saturationFactor).coerceAtMost(1f), (hsv[2] * 0.9f).coerceIn(0.4f, 0.85f))
    }
}
