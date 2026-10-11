package com.metrolist.desktop.utils

import coil3.PlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.storage.ResizableImageDiskCache
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class DesktopImageLoaderTest {
    @Test
    fun sizedDecodesPreserveHiDpiArtworkWithinTheCacheBudget() =
        runBlocking {
            val directory = Files.createTempDirectory("desktop-artwork-test").toFile()
            val loader = DesktopImageLoader.build(PlatformContext.INSTANCE, directory.resolve("cache"))
            try {
                val diskCache = assertIs<ResizableImageDiskCache>(loader.diskCache)
                assertEquals(Settings.shared.maxImageCacheSize * 1024L * 1024L, diskCache.maxSize)
                val artwork = directory.resolve("artwork.png")
                Bitmap().use { bitmap ->
                    bitmap.allocN32Pixels(2000, 2000)
                    bitmap.erase(0xFF336699.toInt())
                    Image.makeFromBitmap(bitmap).use { image ->
                        checkNotNull(image.encodeToData(EncodedImageFormat.PNG)).use { data ->
                            artwork.writeBytes(data.bytes)
                        }
                    }
                }
                val cache = checkNotNull(loader.memoryCache)
                assertEquals(16L * 1024 * 1024, cache.maxSize)
                // A 400 dp cover at 3x density must retain all 1200 physical pixels.
                val displayed =
                    assertIs<SuccessResult>(
                        loader.execute(
                            ImageRequest
                                .Builder(PlatformContext.INSTANCE)
                                .data(artwork)
                                .size(1200, 1200)
                                .memoryCacheKey("displayed")
                                .build(),
                        ),
                    ).image
                repeat(5) { index ->
                    val result =
                        assertIs<SuccessResult>(
                            loader.execute(
                                ImageRequest
                                    .Builder(PlatformContext.INSTANCE)
                                    .data(artwork)
                                    .size(1200, 1200)
                                    .memoryCacheKey("cover-$index")
                                    .build(),
                            ),
                        )
                    assertEquals(1200, result.image.width)
                    assertEquals(1200, result.image.height)
                    assertTrue(cache.size <= cache.maxSize)
                }
                assertEquals(1200, displayed.width)
                assertEquals(1200, displayed.height)
                assertTrue(cache.size < 3L * 1200 * 1200 * 4, "At most two large covers fit in the strong cache")
                val small =
                    assertIs<SuccessResult>(
                        loader.execute(
                            ImageRequest
                                .Builder(PlatformContext.INSTANCE)
                                .data(artwork)
                                .size(96, 96)
                                .memoryCacheKey("palette")
                                .build(),
                        ),
                    )
                assertEquals(96, small.image.width)
                assertEquals(96, small.image.height)
            } finally {
                loader.shutdown()
                loader.diskCache?.shutdown()
                directory.deleteRecursively()
            }
        }
}
