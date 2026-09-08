package com.metrolist.shared.playback.ffmpeg

import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.measureTime

class LiveHttpRangeInputStreamTest {
    @Test
    fun transientInitialFailureRetriesWithinStartupBudget() {
        var requestCount = 0
        val client =
            OkHttpClient
                .Builder()
                .addInterceptor { chain ->
                    requestCount++
                    if (requestCount == 1) throw IOException("transient startup failure")
                    response(chain, ByteArray(8) { it.toByte() }, contentRange = "bytes 0-7/8")
                }.build()
        try {
            HttpRangeInputStream(
                httpClient = client,
                url = "https://rr1.googlevideo.com/videoplayback",
                requestHeaders = emptyMap(),
                mediaSize = 8L,
                startupRequestTimeoutMs = 250L,
            ).use { input ->
                assertEquals(0, input.read())
                assertEquals(2, requestCount)
            }
        } finally {
            client.closeTestResources()
        }
    }

    @Test
    fun stalledInitialRangeRequestIsBounded() {
        val client =
            OkHttpClient
                .Builder()
                .addInterceptor { chain ->
                    while (!chain.call().isCanceled()) Thread.sleep(5L)
                    throw IOException("cancelled")
                }.build()
        try {
            val input =
                HttpRangeInputStream(
                    httpClient = client,
                    url = "https://rr1.googlevideo.com/videoplayback",
                    requestHeaders = emptyMap(),
                    mediaSize = 8L,
                    startupRequestTimeoutMs = 25L,
                )
            try {
                val elapsed =
                    measureTime {
                        assertFailsWith<IOException> {
                            input.read()
                        }
                    }

                assertTrue(elapsed.inWholeMilliseconds < 10_000L)
                assertNotNull(input.streamFailure)
            } finally {
                input.close()
            }
        } finally {
            client.closeTestResources()
        }
    }

    @Test
    fun readsAndSeeksThroughBoundedHttpRanges() {
        val source = ByteArray(32) { it.toByte() }
        val observedRanges = mutableListOf<String>()
        val client =
            OkHttpClient
                .Builder()
                .addInterceptor { chain ->
                    val range = checkNotNull(chain.request().header("Range"))
                    observedRanges += range
                    val (start, end) =
                        range
                            .removePrefix("bytes=")
                            .split('-')
                            .map(String::toInt)
                    response(
                        chain = chain,
                        body = source.copyOfRange(start, end + 1),
                        contentRange = "bytes $start-$end/${source.size}",
                    )
                }.build()
        try {
            HttpRangeInputStream(
                httpClient = client,
                url = "https://rr1.googlevideo.com/videoplayback",
                requestHeaders = mapOf("User-Agent" to "test"),
                mediaSize = source.size.toLong(),
                chunkSize = 8,
            ).use { input ->
                assertContentEquals(source.copyOfRange(0, 4), input.readNBytes(4))
                assertEquals(18L, input.seekToMediaPosition(18))
                assertContentEquals(source.copyOfRange(18, 22), input.readNBytes(4))
                assertEquals(2L, input.seekToMediaPosition(2))
                assertContentEquals(source.copyOfRange(2, 6), input.readNBytes(4))
            }
        } finally {
            client.closeTestResources()
        }

        assertEquals(
            listOf("bytes=0-7", "bytes=18-25"),
            observedRanges,
        )
    }

    private fun response(
        chain: okhttp3.Interceptor.Chain,
        body: ByteArray,
        contentRange: String? = null,
    ): Response =
        Response
            .Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(206)
            .message("Partial Content")
            .apply { contentRange?.let { header("Content-Range", it) } }
            .body(body.toResponseBody())
            .build()

    private fun OkHttpClient.closeTestResources() {
        connectionPool.evictAll()
        dispatcher.executorService.shutdownNow()
    }
}
