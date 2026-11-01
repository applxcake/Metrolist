package com.metrolist.shared.playback.ffmpeg

import com.metrolist.shared.playback.VideoPlayer
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import java.net.InetSocketAddress
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LoopingVideoInputTest {
    @Test
    fun playerLoopsHttpClipWithoutReopeningDecoderOrDownloadingAgain() {
        val bytes =
            "YUV4MPEG2 W64 H36 F25:1 Ip A1:1 C420jpeg\n".toByteArray() +
                (0 until 3)
                    .flatMap {
                        (
                            "FRAME\n".toByteArray() + ByteArray(64 * 36) { 100 } +
                                ByteArray(64 * 36 / 2) { 128.toByte() }
                        ).toList()
                    }.toByteArray()
        val requests = AtomicInteger()
        val frames = CountDownLatch(8)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/cover.mp4") { exchange ->
            requests.incrementAndGet()
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        val player = VideoPlayer(onFrame = { frames.countDown() }, onEnded = {}, looping = true)
        try {
            assertTrue(player.load("http://127.0.0.1:${server.address.port}/cover.mp4", emptyMap()) { 0L })
            val grabber =
                VideoPlayer::class.java
                    .getDeclaredField("grabber")
                    .apply { isAccessible = true }
                    .get(player)
            val codecField = FFmpegFrameGrabber::class.java.getDeclaredField("video_c").apply { isAccessible = true }
            val codec = codecField.get(grabber)
            player.play()
            assertTrue(frames.await(10, TimeUnit.SECONDS))
            assertTrue(codec === codecField.get(grabber))
            assertEquals(1, requests.get())
        } finally {
            runBlocking { player.closeAsync().join() }
            server.stop(0)
        }
    }

    @Test
    fun closingInputCancelsAnInProgressDownload() {
        val responseStarted = CountDownLatch(1)
        val releaseResponse = CountDownLatch(1)
        val executor = Executors.newSingleThreadExecutor()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/cover.mp4") { exchange ->
            try {
                exchange.sendResponseHeaders(200, 1024)
                exchange.responseBody.write(0)
                exchange.responseBody.flush()
                responseStarted.countDown()
                releaseResponse.await(5, TimeUnit.SECONDS)
            } finally {
                exchange.close()
            }
        }
        server.start()
        val input = LoopingVideoInput("http://127.0.0.1:${server.address.port}/cover.mp4", emptyMap())
        try {
            val prepared = executor.submit<Boolean> { input.prepare() }
            assertTrue(responseStarted.await(5, TimeUnit.SECONDS))
            input.close()
            assertFalse(prepared.get(5, TimeUnit.SECONDS))
            assertEquals(-1, input.read())
        } finally {
            releaseResponse.countDown()
            input.close()
            executor.shutdownNow()
            server.stop(0)
        }
    }

    @Test
    fun repeatedRewindsReadCachedBytesWithoutAnotherRequest() {
        val bytes = ByteArray(8192) { it.toByte() }
        val requests = AtomicInteger()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/cover.mp4") { exchange ->
            requests.incrementAndGet()
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            LoopingVideoInput("http://127.0.0.1:${server.address.port}/cover.mp4", emptyMap()).use { input ->
                assertTrue(input.prepare())
                repeat(3) {
                    input.seekToMediaPosition(0)
                    assertContentEquals(bytes, input.readBytes())
                }
                assertEquals(1, requests.get())
                assertEquals(bytes.size.toLong(), input.mediaSize)
            }
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun oversizedAndPlaylistResponsesAreNotCached() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/oversized") { exchange ->
            exchange.sendResponseHeaders(200, 0)
            exchange.responseBody.use { it.write(ByteArray(128)) }
        }
        server.createContext("/playlist") { exchange ->
            exchange.responseHeaders.add("Content-Type", "application/vnd.apple.mpegurl")
            exchange.sendResponseHeaders(200, 0)
            exchange.responseBody.use { it.write("#EXTM3U".toByteArray()) }
        }
        server.start()
        try {
            for (path in listOf("oversized", "playlist")) {
                LoopingVideoInput("http://127.0.0.1:${server.address.port}/$path", emptyMap(), maxBytes = 64).use { input ->
                    assertFalse(input.prepare())
                    assertEquals(-1, input.read())
                }
            }
        } finally {
            server.stop(0)
        }
    }
}
