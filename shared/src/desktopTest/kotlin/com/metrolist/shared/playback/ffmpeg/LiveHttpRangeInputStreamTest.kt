package com.metrolist.shared.playback.ffmpeg

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpTimeout
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.delay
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
            HttpClient(
                MockEngine {
                    requestCount++
                    if (requestCount == 1) throw IOException("transient startup failure")
                    respond(
                        content = ByteArray(8) { it.toByte() },
                        status = HttpStatusCode.PartialContent,
                    )
                },
            ) {
                install(HttpTimeout)
            }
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
            client.close()
        }
    }

    @Test
    fun stalledInitialRangeRequestIsBounded() {
        val client =
            HttpClient(
                MockEngine {
                    delay(250L)
                    respond(
                        content = ByteArray(8),
                        status = HttpStatusCode.PartialContent,
                    )
                },
            ) {
                install(HttpTimeout)
            }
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
            client.close()
        }
    }

    @Test
    fun readsAndSeeksThroughBoundedHttpRanges() {
        val source = ByteArray(32) { it.toByte() }
        val observedRanges = mutableListOf<String>()
        val client =
            HttpClient(
                MockEngine { request ->
                    val range = checkNotNull(request.headers[HttpHeaders.Range])
                    observedRanges += range
                    val (start, end) =
                        range
                            .removePrefix("bytes=")
                            .split('-')
                            .map(String::toInt)
                    respond(
                        content = source.copyOfRange(start, end + 1),
                        status = HttpStatusCode.PartialContent,
                        headers = headersOf(HttpHeaders.ContentRange, "bytes $start-$end/${source.size}"),
                    )
                },
            )
        try {
            HttpRangeInputStream(
                httpClient = client,
                url = "https://rr1.googlevideo.com/videoplayback",
                requestHeaders = mapOf(HttpHeaders.UserAgent to "test"),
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
            client.close()
        }

        assertEquals(
            listOf("bytes=0-7", "bytes=16-23"),
            observedRanges,
        )
    }
}
