package com.metrolist.shared.ui.theme

import androidx.compose.ui.graphics.Color
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import kotlin.test.Test
import kotlin.test.assertEquals

class ArtworkSeedExtractionTest {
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
