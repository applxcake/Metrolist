package com.metrolist.desktop.utils

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.decode.DataSource
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Precision
import com.metrolist.shared.utils.bucketedArtworkUrl
import com.metrolist.shared.utils.canonicalArtworkUrl
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class DesktopArtworkSizingTest {
    @Test
    fun smallRequestsUseBucketsAndCompatibleLargerMemoryEntriesAreReused() =
        runBlocking {
            val url = "https://lh3.googleusercontent.com/artwork=s1200"
            val requests = mutableListOf<String>()
            val bytes =
                Bitmap().use { bitmap ->
                    bitmap.allocN32Pixels(1200, 1200)
                    bitmap.erase(0xFF336699.toInt())
                    Image.makeFromBitmap(bitmap).use { image -> image.encodeToData(EncodedImageFormat.PNG)!!.use { it.bytes } }
                }
            val client =
                OkHttpClient
                    .Builder()
                    .addInterceptor { chain ->
                        val cachedOnly = chain.request().cacheControl.onlyIfCached
                        if (!cachedOnly) requests += chain.request().url.toString()
                        Response
                            .Builder()
                            .request(chain.request())
                            .protocol(Protocol.HTTP_1_1)
                            .code(if (cachedOnly) 504 else 200)
                            .message("test")
                            .body(bytes.toResponseBody("image/png".toMediaType()))
                            .build()
                    }.build()
            lateinit var loader: ImageLoader
            loader =
                ImageLoader
                    .Builder(PlatformContext.INSTANCE)
                    .components {
                        add(ArtworkSizingInterceptor { loader })
                        add(OkHttpNetworkFetcherFactory(callFactory = { client }))
                    }.memoryCache { MemoryCache.Builder().maxSizeBytes(16L * 1024 * 1024).build() }
                    .diskCache(null)
                    .build()

            fun request(size: Int) =
                ImageRequest
                    .Builder(PlatformContext.INSTANCE)
                    .data(url)
                    .size(size)
                    .precision(Precision.INEXACT)
                    .build()
            try {
                assertIs<SuccessResult>(loader.execute(request(128)))
                assertEquals(listOf(bucketedArtworkUrl(url, 128)), requests)
                loader.memoryCache!!.clear()
                assertIs<SuccessResult>(loader.execute(request(1200)))
                val small = assertIs<SuccessResult>(loader.execute(request(128)))
                assertEquals(DataSource.MEMORY_CACHE, small.dataSource)
                assertEquals(listOf(bucketedArtworkUrl(url, 128), canonicalArtworkUrl(url)), requests)
                assertIs<SuccessResult>(
                    loader.execute(
                        request(256)
                            .newBuilder()
                            .memoryCacheKey("explicit")
                            .diskCacheKey("explicit")
                            .build(),
                    ),
                )
                assertEquals(bucketedArtworkUrl(url, 256), requests.last())
            } finally {
                loader.shutdown()
                client.dispatcher.executorService.shutdown()
            }
        }
}
