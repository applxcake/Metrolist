package com.metrolist.shared.ui.components

import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Surface
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ArtworkTextureTest {
    @Test
    fun blurPreservesConstantColorEvenWhenKernelExceedsImage() {
        val pixels = IntArray(6) { 0xffad3581.toInt() }
        blurArtworkPixels(pixels, 2, 3, 10)
        assertTrue(pixels.all { it == 0xffad3581.toInt() })
    }

    @Test
    fun blurFiltersAlphaWithoutBlackFringes() {
        val pixels = IntArray(41 * 41)
        for (y in 12..28) for (x in 12..28) pixels[y * 41 + x] = 0xffff0000.toInt()
        blurArtworkPixels(pixels, 41, 41, 3)
        assertTrue(pixels.any { (it ushr 24) in 1..254 })
        assertTrue(pixels.filter { (it ushr 24) > 0 }.all { (it and 0xffffff) == 0xff0000 })
        assertEquals(0, pixels.first())
    }

    @Test
    fun nonsquareArtworkUsesIndependentBlurAxes() {
        val pixels = IntArray(49 * 49)
        pixels[24 * 49 + 24] = 0xffffffff.toInt()
        blurArtworkPixels(pixels, 49, 49, sigma = 5, sigmaX = 1)
        val horizontal = (0 until 49).count { (pixels[24 * 49 + it] ushr 24) > 0 }
        val vertical = (0 until 49).count { (pixels[it * 49 + 24] ushr 24) > 0 }
        assertTrue(vertical > horizontal)
    }

    @Test
    fun zeroRadiusLeavesPixelsUntouched() {
        val pixels = intArrayOf(0, 0xff123456.toInt(), 0x80987654.toInt())
        val original = pixels.copyOf()
        blurArtworkPixels(pixels, 3, 1, 0)
        assertContentEquals(original, pixels)
    }

    @Test
    fun cropPreservesAspectAndArtistAlignment() {
        val crop = artworkCrop(200f, 100f, 1f, ArtworkBackdropStyle(48f, verticalBias = -0.65f))
        assertContentEquals(floatArrayOf(0f, -17.500002f, 200f, 200f), crop)
        val mirror = artworkCrop(200f, 300f, 2f, ArtworkBackdropStyle(48f, mirrorSeam = 0.6f))
        assertTrue(abs(mirror[0] + 80f) < 0.001f)
        assertEquals(0f, mirror[1])
        assertTrue(abs(mirror[3] - 180f) < 0.001f)
    }

    @Test
    fun radiusUsesDisplayScaleBuckets() {
        assertEquals(artworkBlurBucket(100f, 1000f), artworkBlurBucket(200f, 2000f))
        assertEquals(artworkBlurBucket(100f, 1000f), artworkBlurBucket(100f, 1001f))
    }

    @Test
    fun legacyBlurScalesToLandscapeArtworkWithoutLosingItsEffect() {
        val squareRadius = artworkLegacyBlurRadius(100f, 1000f, 128)
        val wideRadius = artworkLegacyBlurRadius(100f, 1000f, 72)
        assertTrue(wideRadius in 1 until squareRadius)
        val pixels = IntArray(128 * 72)
        pixels[36 * 128 + 64] = 0xffffffff.toInt()
        blurArtworkPixels(pixels, 128, 72, wideRadius)
        assertTrue((pixels[36 * 128 + 64] ushr 24) < 255)
        assertTrue((pixels[36 * 128 + 65] ushr 24) > 0)
    }

    @Test
    fun sharedShaderCompilesAndAppliesScrim() {
        val pixel = render(liquid = false, alpha = 1f, scrim = 0.5f)
        assertEquals(255, pixel ushr 24)
        assertTrue(((pixel ushr 16) and 255) in 126..129)
        assertEquals(0, pixel and 0xffff)
    }

    @Test
    fun liquidCrossfadeEndpointsUseCorrectTexture() {
        val active = render(liquid = true, alpha = 1f)
        val previous = render(liquid = true, alpha = 0f)
        assertTrue(((active ushr 16) and 255) > (active and 255))
        assertTrue((previous and 255) > ((previous ushr 16) and 255))
        assertEquals(255, active ushr 24)
        assertEquals(255, previous ushr 24)
    }

    @Test
    fun layeredSamplesKeepTheirOwnCoordinates() {
        val pixel = render(liquid = true, alpha = 1f, patterned = true)
        assertTrue((pixel and 255) > ((pixel ushr 16) and 255), "Topmost blue layer must cover the red center layer")
    }

    private fun render(
        liquid: Boolean,
        alpha: Float,
        scrim: Float = 0f,
        patterned: Boolean = false,
    ): Int =
        RuntimeEffect.makeForShader(artworkBackgroundShader).use { effect ->
            RuntimeShaderBuilder(effect).use { builder ->
                Surface.makeRasterN32Premul(224, 224).use { red ->
                    Surface.makeRasterN32Premul(224, 224).use { blue ->
                        red.canvas.clear(0xffff0000.toInt())
                        if (patterned) {
                            red.canvas.clear(0)
                            Paint().use { paint ->
                                paint.color = 0xffff0000.toInt()
                                red.canvas.drawRect(Rect.makeXYWH(48f, 48f, 128f, 128f), paint)
                                paint.color = 0xff0000ff.toInt()
                                red.canvas.drawRect(Rect.makeXYWH(48f, 48f, 128f, 32f), paint)
                            }
                        }
                        blue.canvas.clear(0xff0000ff.toInt())
                        red.makeImageSnapshot().use { active ->
                            blue.makeImageSnapshot().use { previous ->
                                active.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP).use { activeShader ->
                                    previous.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP).use { previousShader ->
                                        builder.child("artwork", activeShader)
                                        builder.child("previous", previousShader)
                                        builder.uniform("viewport", 32f, 32f)
                                        builder.uniform("ratios", 1f, 1f)
                                        builder.uniform("cosines", 1f, 1f, 1f)
                                        builder.uniform("sines", 0f, 0f, 0f)
                                        builder.uniform("crossfade", alpha)
                                        builder.uniform("liquid", if (liquid) 1f else 0f)
                                        builder.uniform("crop", 0f, 0f, 32f, 32f)
                                        builder.uniform("treatment", scrim, 0f, 0f, 0f)
                                        builder.uniform("mirror", 0f, 0f)
                                        builder.makeShader().use { shader ->
                                            Surface.makeRasterN32Premul(32, 32).use { output ->
                                                Paint().use { paint ->
                                                    paint.shader = shader
                                                    output.canvas.drawRect(Rect.makeWH(32f, 32f), paint)
                                                }
                                                Bitmap().use { bitmap ->
                                                    bitmap.allocN32Pixels(32, 32)
                                                    output.makeImageSnapshot().use { assertTrue(it.readPixels(bitmap)) }
                                                    bitmap.getColor(16, if (patterned) 28 else 16)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
}
