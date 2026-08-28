package com.metrolist.shared.playback.ffmpeg

import okhttp3.OkHttpClient
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HttpRangeInputStreamTest {
    @Test
    fun closeCancelsAnActiveRangeRequest() {
        val requestStarted = CountDownLatch(1)
        val client =
            OkHttpClient
                .Builder()
                .addInterceptor { chain ->
                    requestStarted.countDown()
                    while (!chain.call().isCanceled()) Thread.sleep(10L)
                    throw IOException("cancelled")
                }.build()
        val input =
            HttpRangeInputStream(
                httpClient = client,
                url = "https://media.example.test/videoplayback",
                requestHeaders = emptyMap(),
                mediaSize = 1_024,
            )
        val readFinished = CountDownLatch(1)
        val reader =
            thread(isDaemon = true) {
                runCatching { input.read(ByteArray(1)) }
                readFinished.countDown()
            }

        try {
            assertTrue(requestStarted.await(5, TimeUnit.SECONDS), "Range request did not start")
            input.close()
            assertTrue(readFinished.await(5, TimeUnit.SECONDS), "Range request was not cancelled")
            reader.join(5_000)
            assertFalse(reader.isAlive)
        } finally {
            input.close()
            client.connectionPool.evictAll()
            client.dispatcher.executorService.shutdownNow()
        }
    }

    @Test
    fun initialBufferedBytePositionMatchesInitialPosition() {
        val client = OkHttpClient.Builder().build()
        val input =
            HttpRangeInputStream(
                httpClient = client,
                url = "https://media.example.test/videoplayback",
                requestHeaders = emptyMap(),
                mediaSize = 1_024,
            )
        try {
            kotlin.test.assertEquals(0L, input.mediaPosition)
            kotlin.test.assertEquals(0L, input.bufferedBytePosition)
        } finally {
            input.close()
            client.connectionPool.evictAll()
            client.dispatcher.executorService.shutdownNow()
        }
    }
}
