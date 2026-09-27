package com.metrolist.desktop.storage

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import java.net.InetSocketAddress
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class DownloadStreamingTest {
    @Test
    fun downloadsWriteToDiskBeforeTheResponseCompletes() =
        verifyStreaming(DownloadManager.getDefaultDownloadDir()) { url, name ->
            DownloadManager.downloadUrlSingle(url, name, true, emptyMap(), null)?.let(::File)
        }

    @Test
    fun automaticCacheWritesToDiskBeforeTheResponseCompletes() =
        verifyStreaming(SongCacheManager.cacheDir) { url, name ->
            SongCacheManager.fetch(url, name, true)
        }

    private fun verifyStreaming(
        directory: File,
        download: suspend (String, String) -> File?,
    ) = runBlocking {
        val name = "streaming-test-${UUID.randomUUID()}"
        val firstBytesSent = CountDownLatch(1)
        val finishBody = CountDownLatch(1)
        val block = ByteArray(64 * 1024) { 7 }
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/media") { exchange ->
            exchange.use {
                it.responseHeaders.add("Content-Type", "image/png")
                it.sendResponseHeaders(200, block.size * 2L)
                it.responseBody.write(block)
                it.responseBody.flush()
                firstBytesSent.countDown()
                finishBody.await(10, TimeUnit.SECONDS)
                it.responseBody.write(block)
            }
        }
        server.start()
        val job = async(Dispatchers.IO) { download("http://127.0.0.1:${server.address.port}/media", name) }
        try {
            assertTrue(firstBytesSent.await(5, TimeUnit.SECONDS))
            withTimeout(3_000.milliseconds) {
                while (directory.listFiles().orEmpty().none { it.name.startsWith(name) && it.length() > 0 }) {
                    delay(10.milliseconds)
                }
            }
            finishBody.countDown()
            val result = assertNotNull(withTimeout(5_000.milliseconds) { job.await() })
            assertEquals(block.size * 2L, result.length())
            assertTrue(result.readBytes().all { it == 7.toByte() })
        } finally {
            finishBody.countDown()
            job.cancelAndJoin()
            server.stop(0)
            directory
                .listFiles()
                .orEmpty()
                .filter { it.name.startsWith(name) }
                .forEach { it.delete() }
        }
    }
}
