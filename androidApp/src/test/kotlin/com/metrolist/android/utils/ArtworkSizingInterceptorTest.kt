package com.metrolist.android.utils

import android.graphics.Bitmap
import coil3.ImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.decode.BlackholeDecoder
import coil3.decode.DataSource
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.size.Scale
import com.metrolist.shared.utils.ArtworkSizingInterceptor
import com.metrolist.shared.utils.bucketedArtworkUrl
import com.metrolist.shared.utils.canonicalArtworkUrl
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(manifest = Config.NONE, sdk = [33])
class ArtworkSizingInterceptorTest {
    private val context = RuntimeEnvironment.getApplication()
    private val url = "https://lh3.googleusercontent.com/artwork=s1200"

    @Test
    fun expandedPlayerFetchesLargerArtworkAfterAListThumbnailWasCached() =
        runBlocking {
            val requests = mutableListOf<String>()
            val loader = loader(requests)
            val thumbnail = url.replace("s1200", "s100")
            try {
                assertTrue(loader.execute(request(96).newBuilder().data(thumbnail).build()) is SuccessResult)
                val expanded = loader.execute(request(600).newBuilder().data(thumbnail).build())
                assertTrue(expanded.toString(), expanded is SuccessResult)
                assertEquals(600, (expanded as SuccessResult).image.width)
                assertEquals(listOf(bucketedArtworkUrl(thumbnail, 96), bucketedArtworkUrl(thumbnail, 600)), requests)
            } finally {
                loader.shutdown()
            }
        }

    @Test
    fun smallCachedCoverServesExpandedPlayerOfflineWithoutAnotherNetworkRequest() =
        runBlocking {
            val requests = mutableListOf<String>()
            var connected = true
            val loader = loader(requests) { connected }
            try {
                assertTrue(loader.execute(request(256)) is SuccessResult)
                loader.memoryCache!!.clear()
                connected = false
                val result = loader.execute(request(1200))
                assertTrue(result.toString(), result is SuccessResult)
                assertEquals(DataSource.DISK, (result as SuccessResult).dataSource)
                assertEquals(listOf(bucketedArtworkUrl(url, 256)), requests)
            } finally {
                loader.shutdown()
            }
        }

    @Test
    fun fullscreenCropFetchesLargerSourceAndRetainsEnoughPixelsAfterThumbnailWasCached() =
        runBlocking {
            val requests = mutableListOf<String>()
            val loader = loader(requests, sourceSize = 2400)
            try {
                assertTrue(loader.execute(request(96)) is SuccessResult)
                for ((width, height) in listOf(1080 to 1584, 2400 to 1080)) {
                    val result =
                        loader.execute(
                            request(width)
                                .newBuilder()
                                .size(width, height)
                                .scale(Scale.FILL)
                                .build(),
                        )
                    assertTrue(result.toString(), result is SuccessResult)
                    val image = (result as SuccessResult).image
                    assertTrue("Decoded width ${image.width} must cover $width", image.width >= width)
                    assertTrue("Decoded height ${image.height} must cover $height", image.height >= height)
                }
                assertEquals(listOf(bucketedArtworkUrl(url, 96), bucketedArtworkUrl(url, 2400)), requests)
            } finally {
                loader.shutdown()
            }
        }

    @Test
    fun fullscreenCropFallsBackToSmallerDiskArtworkOffline() =
        runBlocking {
            val requests = mutableListOf<String>()
            var connected = true
            val loader = loader(requests) { connected }
            try {
                assertTrue(loader.execute(request(256)) is SuccessResult)
                loader.memoryCache!!.clear()
                connected = false
                val result =
                    loader.execute(
                        request(1080)
                            .newBuilder()
                            .size(1080, 1584)
                            .scale(Scale.FILL)
                            .build(),
                    )
                assertTrue(result.toString(), result is SuccessResult)
                assertEquals(DataSource.DISK, (result as SuccessResult).dataSource)
                assertEquals(listOf(bucketedArtworkUrl(url, 256)), requests)
            } finally {
                loader.shutdown()
            }
        }

    @Test
    fun largerMemoryEntryServesSmallArtworkWithoutNetwork() =
        runBlocking {
            val requests = mutableListOf<String>()
            val loader = loader(requests)
            try {
                loader.memoryCache!![MemoryCache.Key(canonicalArtworkUrl(url))] =
                    MemoryCache.Value(Bitmap.createBitmap(600, 600, Bitmap.Config.ARGB_8888).asImage())
                val result = loader.execute(request(128).newBuilder().precision(Precision.INEXACT).build())
                assertTrue(result.toString(), result is SuccessResult)
                assertEquals(DataSource.MEMORY_CACHE, (result as SuccessResult).dataSource)
                assertTrue(requests.isEmpty())
            } finally {
                loader.shutdown()
            }
        }

    @Test
    fun largerMemoryEntryRespectsRequestKeyExtras() =
        runBlocking {
            val requests = mutableListOf<String>()
            val loader = loader(requests)
            try {
                val extras = mapOf("variant" to "round")
                loader.memoryCache!![MemoryCache.Key(canonicalArtworkUrl(url), extras)] =
                    MemoryCache.Value(Bitmap.createBitmap(600, 600, Bitmap.Config.ARGB_8888).asImage())
                val result =
                    loader.execute(
                        request(128)
                            .newBuilder()
                            .memoryCacheKeyExtra("variant", "round")
                            .precision(Precision.INEXACT)
                            .build(),
                    )
                assertTrue(result.toString(), result is SuccessResult)
                assertEquals(DataSource.MEMORY_CACHE, (result as SuccessResult).dataSource)
                assertTrue(requests.isEmpty())
            } finally {
                loader.shutdown()
            }
        }

    @Test
    fun legacyDiskEntryServesSmallArtworkAfterMemoryEviction() =
        runBlocking {
            val requests = mutableListOf<String>()
            val loader = loader(requests)
            try {
                assertTrue(loader.execute(request(1200)) is SuccessResult)
                loader.memoryCache!!.clear()
                val result = loader.execute(request(128))
                assertTrue(result.toString(), result is SuccessResult)
                assertEquals(DataSource.DISK, (result as SuccessResult).dataSource)
                assertEquals(listOf(canonicalArtworkUrl(url)), requests)
            } finally {
                loader.shutdown()
            }
        }

    @OptIn(ExperimentalCoilApi::class)
    @Test
    fun diskOnlyPrefetchUsesTheSmallConsumerBucket() =
        runBlocking {
            val requests = mutableListOf<String>()
            val loader = loader(requests)
            try {
                val prefetch =
                    request(256)
                        .newBuilder()
                        .memoryCachePolicy(CachePolicy.DISABLED)
                        .decoderFactory(BlackholeDecoder.Factory())
                        .build()
                assertTrue(loader.execute(prefetch) is SuccessResult)
                assertEquals(0L, loader.memoryCache!!.size)
                val result = loader.execute(request(128))
                assertTrue(result.toString(), result is SuccessResult)
                assertEquals(DataSource.DISK, (result as SuccessResult).dataSource)
                assertEquals(listOf(bucketedArtworkUrl(url, 256)), requests)
            } finally {
                loader.shutdown()
            }
        }

    @Test
    fun incompatibleMemoryEntryFallsBackToSmallBucketAndRevisionDoesNotReuseOldDiskEntry() =
        runBlocking {
            val requests = mutableListOf<String>()
            val loader = loader(requests)
            try {
                loader.memoryCache!![MemoryCache.Key(canonicalArtworkUrl(url))] =
                    MemoryCache.Value(Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).asImage())
                assertTrue(loader.execute(request(128).newBuilder().precision(Precision.EXACT).build()) is SuccessResult)
                assertEquals(listOf(bucketedArtworkUrl(url, 128)), requests)
                assertTrue(loader.execute(request(128).newBuilder().data("$url#metrolist-refresh=2").build()) is SuccessResult)
                assertEquals(2, requests.size)
            } finally {
                loader.shutdown()
            }
        }

    private fun request(size: Int) =
        ImageRequest
            .Builder(context)
            .data(url)
            .size(size)
            .allowHardware(false)
            .build()

    private fun loader(
        requests: MutableList<String>,
        sourceSize: Int = 600,
        connected: () -> Boolean = { true },
    ): ImageLoader {
        val bytes =
            ByteArrayOutputStream()
                .also {
                    Bitmap.createBitmap(sourceSize, sourceSize, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it)
                }.toByteArray()
        val client =
            OkHttpClient
                .Builder()
                .addInterceptor { chain ->
                    // This in-memory transport must honor the cache-only request just as OkHttp's cache does.
                    if (chain.request().cacheControl.onlyIfCached) {
                        return@addInterceptor Response
                            .Builder()
                            .request(chain.request())
                            .protocol(Protocol.HTTP_1_1)
                            .code(504)
                            .message("Unsatisfiable Request")
                            .body(ByteArray(0).toResponseBody())
                            .build()
                    }
                    requests += chain.request().url.toString()
                    Response
                        .Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(bytes.toResponseBody("image/png".toMediaType()))
                        .build()
                }.build()
        lateinit var loader: ImageLoader
        loader =
            ImageLoader
                .Builder(context)
                .memoryCache {
                    val cache = MemoryCache.Builder().maxSizeBytes(8L * 1024 * 1024).build()
                    object : MemoryCache by cache {
                        override val keys: Set<MemoryCache.Key>
                            get() = error("Artwork requests must not enumerate memory cache keys")
                    }
                }.diskCache {
                    DiskCache
                        .Builder()
                        .directory(
                            Files.createTempDirectory("artwork-cache-test").toFile().toOkioPath(),
                        ).maxSizeBytes(16L * 1024 * 1024)
                        .build()
                }.components {
                    add(ArtworkSizingInterceptor(isNetworkConnected = connected) { loader })
                    add(OkHttpNetworkFetcherFactory(callFactory = { client }))
                }.build()
        return loader
    }
}
