package com.metrolist.shared.utils

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.disk.DiskCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import okio.Path.Companion.toOkioPath
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class ArtworkSizingInterceptorTest {
    private val png =
        Image
            .makeFromBitmap(Bitmap().apply { allocN32Pixels(8, 8) })
            .encodeToData(EncodedImageFormat.PNG)!!
            .bytes

    private fun load(
        connected: Boolean,
        firstBody: ByteArray,
    ): Pair<Any, Int> {
        val requests = AtomicInteger()
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/") { exchange ->
            val body = if (requests.incrementAndGet() == 1) firstBody else png
            exchange.responseHeaders.add("Content-Type", if (body.isEmpty()) "text/html" else "image/png")
            exchange.sendResponseHeaders(200, if (body.isEmpty()) -1 else body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        val directory = Files.createTempDirectory("artwork-cache").toFile()
        try {
            lateinit var loader: ImageLoader
            loader =
                ImageLoader
                    .Builder(PlatformContext.INSTANCE)
                    .components {
                        add(ArtworkSizingInterceptor(isNetworkConnected = { connected }) { loader })
                        add(OkHttpNetworkFetcherFactory())
                    }.diskCache { DiskCache.Builder().directory(directory.toOkioPath()).build() }
                    .memoryCache(null)
                    .build()
            val url = "http://${server.address.hostString}:${server.address.port}/photo"
            val request =
                ImageRequest
                    .Builder(PlatformContext.INSTANCE)
                    .data(url)
                    .size(8, 8)
                    .build()
            return runBlocking { loader.execute(request) } to requests.get()
        } finally {
            server.stop(0)
            directory.deleteRecursively()
        }
    }

    @Test
    fun `an unreadable response is dropped from the disk cache and fetched again`() {
        val (result, requests) = load(connected = true, firstBody = ByteArray(0))
        assertIs<SuccessResult>(result)
        assertEquals(2, requests)
    }

    @Test
    fun `an unreadable entry stays put while offline`() {
        val (_, requests) = load(connected = false, firstBody = ByteArray(0))
        assertEquals(0, requests)
    }
}
