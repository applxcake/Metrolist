package com.metrolist.shared.ui.mobile

import androidx.compose.ui.graphics.asComposeImageBitmap
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Image
import org.jetbrains.skia.impl.use
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IosLyricsSharingTest {
    @Test
    fun exportedImageIsPngAndPreservesDimensionsAndPixels() {
        Bitmap().use { skiaBitmap ->
            assertTrue(skiaBitmap.allocN32Pixels(3, 2))
            skiaBitmap.erase(0xFFFF0000.toInt())
            val bitmap = skiaBitmap.asComposeImageBitmap()
            val bytes = encodeLyricsPng(bitmap)

            assertContentEquals(bytes, encodeLyricsPng(bitmap))
            assertContentEquals(byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10), bytes.copyOf(8))
            Image.makeFromEncoded(bytes).use { decoded ->
                assertEquals(3, decoded.width)
                assertEquals(2, decoded.height)
                Bitmap.makeFromImage(decoded).use { pixels ->
                    assertEquals(0xFFFF0000.toInt(), pixels.getColor(0, 0))
                    assertEquals(0xFFFF0000.toInt(), pixels.getColor(2, 1))
                }
            }
        }
    }
}
