package com.metrolist.shared.ui.theme

import androidx.compose.ui.graphics.Color
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ArtworkSeedExtractionTest {
    @Test
    fun largeCachedCoversMatchSmallPaletteSamplesAndRemainUsable() {
        val extractor = ThemeColorExtractor()
        Bitmap().use { cover ->
            cover.allocPixels(ImageInfo(2400, 1600, ColorType.RGBA_8888, ColorAlphaType.PREMUL))
            cover.erase(0xFFCC3311.toInt())
            cover.setImmutable()
            Bitmap().use { sample ->
                sample.allocPixels(ImageInfo(96, 64, ColorType.RGBA_8888, ColorAlphaType.PREMUL))
                sample.erase(0xFFCC3311.toInt())
                sample.setImmutable()
                assertEquals(extractor.extractSeedColor(sample), extractor.extractSeedColor(cover))
                assertEquals(
                    extractor.extractGradientColors(sample, Color.Blue),
                    extractor.extractGradientColors(cover, Color.Blue),
                )
                assertEquals(extractor.isArtworkBright(sample), extractor.isArtworkBright(cover))
            }
            assertEquals(2400, cover.width)
            assertEquals(1600, cover.height)
            assertEquals(0xFFCC3311.toInt(), cover.getColor(0, 0))
        }
    }

    @Test
    fun largeTransparentAndBrightImagesPreserveAlphaAndBrightness() {
        val extractor = ThemeColorExtractor()
        Bitmap().use { bitmap ->
            bitmap.allocN32Pixels(2000, 1200)
            bitmap.erase(0)
            Image.makeFromBitmap(bitmap).use { transparent ->
                assertEquals(ArtworkFallbackSeedColor, extractor.extractSeedColor(transparent))
                assertFalse(extractor.isArtworkBright(transparent))
            }
            bitmap.erase(0xFFFFFFFF.toInt())
            Image.makeFromBitmap(bitmap).use { bright ->
                assertTrue(extractor.isArtworkBright(bright))
            }
        }
    }

    @Test
    fun skiaRgbaWithTransparencyMatchesSharedPixelSelection() {
        val width = 128
        val height = 128
        val pixels = ByteArray(width * height * 4)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val offset = (y * width + x) * 4
                pixels[offset] = if (x < width / 2) 0xCC.toByte() else 0x00
                pixels[offset + 1] = if (x < width / 2) 0x33 else 0xFF.toByte()
                pixels[offset + 2] = if (x < width / 2) 0x11 else 0x00
                pixels[offset + 3] = if (x < width / 2) 0xFF.toByte() else 0x00
            }
        }
        val info = ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL)
        Image.makeRaster(info, pixels, width * 4).use { image ->
            assertEquals(Color(0xFFCC3311), ThemeColorExtractor().extractSeedColor(image))
        }
    }
}
