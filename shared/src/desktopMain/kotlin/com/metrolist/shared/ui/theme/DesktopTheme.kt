/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Typeface
import com.materialkolor.PaletteStyle
import com.materialkolor.rememberDynamicColorScheme
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.ThemePaletteStyle
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import java.util.Locale

@Composable
actual fun rememberDynamicColorScheme(
    seedColor: Color,
    isDark: Boolean,
): ColorScheme {
    val paletteStyle =
        when (Settings.shared.themePaletteStyle) {
            ThemePaletteStyle.TONAL_SPOT -> PaletteStyle.TonalSpot
            ThemePaletteStyle.VIBRANT -> PaletteStyle.Vibrant
            ThemePaletteStyle.EXPRESSIVE -> PaletteStyle.Expressive
            ThemePaletteStyle.RAINBOW -> PaletteStyle.Rainbow
            ThemePaletteStyle.FRUIT_SALAD -> PaletteStyle.FruitSalad
            ThemePaletteStyle.MONOCHROME -> PaletteStyle.Monochrome
            ThemePaletteStyle.NEUTRAL -> PaletteStyle.Neutral
        }

    return rememberDynamicColorScheme(
        seedColor = seedColor,
        isDark = isDark,
        style = paletteStyle,
    )
}

@Composable
actual fun localeAwareSystemFontFamily(languageTag: String): FontFamily =
    remember(languageTag) {
        resolveLocaleAwareSystemFontFamily(languageTag)
    }

private fun resolveLocaleAwareSystemFontFamily(languageTag: String): FontFamily {
    val locale = Locale.forLanguageTag(languageTag)
    val sample = locale.getDisplayName(locale)
    val manager = FontMgr.default
    val base = manager.matchFamilyStyle(null, FontStyle.NORMAL) ?: return FontFamily.Default
    val missingCodePoint = sample.codePoints().toArray().firstOrNull { base.getUTF32Glyph(it).toInt() == 0 }
    if (missingCodePoint == null) {
        base.close()
        return FontFamily.Default
    }

    val matched =
        manager.matchFamilyStyleCharacter(
            base.familyName,
            FontStyle.NORMAL,
            arrayOf(languageTag),
            missingCodePoint,
        )
    base.close()
    return matched?.let { FontFamily(Typeface(it)) } ?: FontFamily.Default
}

actual class ThemeColorExtractor {
    actual fun extractSeedColor(image: Any): Color =
        withImage(image) { skiaImage ->
            Bitmap().use { bitmap ->
                val imageInfo = ImageInfo(skiaImage.width, skiaImage.height, ColorType.RGBA_8888, ColorAlphaType.PREMUL)
                bitmap.allocPixels(imageInfo)
                Canvas(bitmap).use { it.drawImage(skiaImage, 0f, 0f) }

                val pixels = bitmap.readPixels(imageInfo, bitmap.rowBytes, 0, 0) ?: return@withImage DefaultThemeColor

                val colorsToPopulation = mutableMapOf<Int, Int>()
                val step = (skiaImage.width * skiaImage.height / 2000).coerceAtLeast(1)
                for (i in 0 until (skiaImage.width * skiaImage.height) step step) {
                    val offset = i * 4
                    if (offset + 3 >= pixels.size) break
                    val r = pixels[offset].toInt() and 0xFF
                    val g = pixels[offset + 1].toInt() and 0xFF
                    val b = pixels[offset + 2].toInt() and 0xFF
                    val argb = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

                    val hsv = Color(argb).toHsv()
                    if (hsv[2] !in 0.1f..0.9f || hsv[1] < 0.05f) continue

                    colorsToPopulation[argb] = colorsToPopulation.getOrDefault(argb, 0) + 1
                }

                val bestColorArgb =
                    colorsToPopulation
                        .maxByOrNull { entry ->
                            val hsv = Color(entry.key).toHsv()
                            val score = entry.value.toFloat() * (hsv[1] + 0.1f)
                            score
                        }?.key ?: DefaultThemeColor.toArgb()

                Color(bestColorArgb)
            }
        }

    actual fun extractGradientColors(
        image: Any,
        fallback: Color,
    ): List<Color> =
        withImage(image) { skiaImage ->
            Bitmap().use { bitmap ->
                val imageInfo = ImageInfo(skiaImage.width, skiaImage.height, ColorType.RGBA_8888, ColorAlphaType.PREMUL)
                bitmap.allocPixels(imageInfo)
                Canvas(bitmap).use { it.drawImage(skiaImage, 0f, 0f) }

                val pixels = bitmap.readPixels(imageInfo, bitmap.rowBytes, 0, 0) ?: return@withImage getGradientColors(fallback)

                val colorCounts = mutableMapOf<Int, Int>()
                val step = (skiaImage.width * skiaImage.height / 1000).coerceAtLeast(1)

                for (i in 0 until (skiaImage.width * skiaImage.height) step step) {
                    val offset = i * 4
                    if (offset + 3 >= pixels.size) break
                    val r = pixels[offset].toInt() and 0xFF
                    val g = pixels[offset + 1].toInt() and 0xFF
                    val b = pixels[offset + 2].toInt() and 0xFF
                    val argb = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

                    val hsv = Color(argb).toHsv()
                    if (hsv[2] !in 0.1f..0.9f || hsv[1] < 0.05f) continue

                    colorCounts[argb] = colorCounts.getOrDefault(argb, 0) + 1
                }

                val topColors =
                    colorCounts.entries
                        .sortedByDescending { it.value * (Color(it.key).toHsv()[1] + 0.1f) }
                        .take(3)
                        .map { Color(it.key) }

                when (topColors.size) {
                    0 -> {
                        getGradientColors(fallback)
                    }

                    1 -> {
                        getGradientColors(topColors[0])
                    }

                    2 -> {
                        val c1 = topColors[0]
                        val c2 = topColors[1]
                        val hsv1 = c1.toHsv()
                        val c3 = Color.hsv((hsv1[0] + 30f) % 360f, hsv1[1].coerceIn(0.3f, 0.5f), 0.1f)
                        listOf(c1, c2, c3, Color.Black)
                    }

                    else -> {
                        val c1 = topColors[0]
                        val c2 = topColors[1]
                        val c3 = topColors[2]
                        listOf(c1, c2, c3, Color.Black)
                    }
                }
            }
        }

    actual fun isArtworkBright(image: Any): Boolean =
        withImage(image) { skiaImage ->
            Bitmap().use { bitmap ->
                val imageInfo = ImageInfo(skiaImage.width, skiaImage.height, ColorType.RGBA_8888, ColorAlphaType.PREMUL)
                bitmap.allocPixels(imageInfo)
                Canvas(bitmap).use { it.drawImage(skiaImage, 0f, 0f) }
                val pixels = bitmap.readPixels(imageInfo, bitmap.rowBytes, 0, 0) ?: return@withImage false
                val step = (skiaImage.width * skiaImage.height / 1000).coerceAtLeast(1)
                var total = 0.0
                var count = 0
                for (i in 0 until (skiaImage.width * skiaImage.height) step step) {
                    val off = i * 4
                    if (off + 2 >= pixels.size) break
                    val r = (pixels[off].toInt() and 0xFF) / 255f
                    val g = (pixels[off + 1].toInt() and 0xFF) / 255f
                    val b = (pixels[off + 2].toInt() and 0xFF) / 255f
                    total += 0.299 * r + 0.587 * g + 0.114 * b
                    count++
                }
                count > 0 && (total / count) > 0.4
            }
        }

    private fun <T> withImage(
        image: Any,
        block: (Image) -> T,
    ): T {
        val ownedImage =
            when (image) {
                is Image -> null
                is Bitmap -> bitmapToImage(image)
                else -> throw IllegalArgumentException("Unsupported image type: ${image::class.simpleName}")
            }
        val skiaImage = ownedImage ?: (image as Image)
        ownedImage.use { ownedImage ->
            return block(skiaImage)
        }
    }

    private fun bitmapToImage(bitmap: Bitmap): Image {
        val imageInfo = ImageInfo(bitmap.width, bitmap.height, ColorType.RGBA_8888, ColorAlphaType.PREMUL)
        val pixels = bitmap.readPixels(imageInfo, bitmap.rowBytes, 0, 0) ?: throw IllegalStateException("Cannot read bitmap pixels")
        return Image.makeRaster(imageInfo, pixels, bitmap.rowBytes)
    }
}
