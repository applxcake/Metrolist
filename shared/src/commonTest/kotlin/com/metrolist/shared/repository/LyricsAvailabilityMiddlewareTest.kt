package com.metrolist.shared.repository

import com.metrolist.shared.api.lyrics.LyricsAvailabilityClient
import com.metrolist.shared.api.lyrics.LyricsFetcher
import com.metrolist.shared.api.lyrics.LyricsTranslationClient
import com.metrolist.shared.api.lyrics.MlxBuilder
import com.metrolist.shared.deviceconnect.DeviceCrypto
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.model.LyricsWithProvider
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class LyricsAvailabilityMiddlewareTest {
    @Test
    fun contactsMiddlewareBeforeProvidersAndReportsOnlyAttempts() =
        runBlocking {
            val events = mutableListOf<String>()
            var reportBody = ""
            val engine =
                MockEngine { request ->
                    verifySignature(request.headers["X-Lyprio-Timestamp"], request.headers["X-Lyprio-Signature"], request.body)
                    when (request.url.encodedPath) {
                        "/v1/availability/query" -> {
                            events += "query"
                            respond(
                                """{"providers":[{"provider":"LRCLIB","hasLyrics":false}]}""",
                                HttpStatusCode.OK,
                                JSON_HEADERS,
                            )
                        }

                        "/v1/availability/report" -> {
                            events += "report"
                            reportBody = (request.body as TextContent).text
                            respond("", HttpStatusCode.NoContent)
                        }

                        else -> {
                            error("Unexpected path ${request.url.encodedPath}")
                        }
                    }
                }
            val httpClient = HttpClient(engine)
            val availability =
                assertNotNull(
                    LyricsAvailabilityClient.createOrNull(
                        httpClient = httpClient,
                        baseUrl = "https://lyprio.test",
                        signingKeyBase64 = TEST_KEY_BASE64,
                        nowEpochSeconds = { TEST_TIMESTAMP },
                    ),
                )
            val lyrics = MlxBuilder().meta("KuGou").line(1_000, "Line").build()
            val fetcher =
                object : LyricsFetcher {
                    override suspend fun getLyrics(
                        title: String,
                        artist: String,
                        duration: Long?,
                        album: String?,
                        videoId: String?,
                        provider: LyricsProvider,
                    ): LyricsWithProvider? {
                        events += "provider:${provider.name}"
                        return LyricsWithProvider(lyrics, provider.name)
                    }
                }

            httpClient.use {
                val result =
                    LyricsRepository(
                        lyricsClient = fetcher,
                        lyricsTranslationClient = LyricsTranslationClient(httpClient),
                        lyricsAvailabilityClient = availability,
                    ).getLyrics(
                        videoId = "abcdefghijk",
                        title = "Title",
                        artist = "Artist",
                        duration = 180_000,
                        preferredProviders = listOf(LyricsProvider.LRCLIB, LyricsProvider.KUGOU),
                    )

                assertEquals("KUGOU", result?.provider)
                assertEquals(listOf("query", "provider:KUGOU", "report"), events)
                val report = Json.parseToJsonElement(reportBody).jsonObject
                assertEquals("abcdefghijk", report.getValue("videoId").jsonPrimitive.content)
                val results = report.getValue("results").jsonArray
                assertEquals(1, results.size)
                assertEquals(
                    "KUGOU",
                    results[0]
                        .jsonObject
                        .getValue("provider")
                        .jsonPrimitive.content,
                )
                assertEquals(
                    true,
                    results[0]
                        .jsonObject
                        .getValue("hasLyrics")
                        .jsonPrimitive.boolean,
                )
            }
        }

    @Test
    fun middlewareFailureFailsOpenAndReportsProviderResults() =
        runBlocking {
            val calls = mutableListOf<LyricsProvider>()
            var requestCount = 0
            val engine =
                MockEngine {
                    requestCount++
                    if (requestCount == 1) {
                        respond("", HttpStatusCode.ServiceUnavailable)
                    } else {
                        respond("", HttpStatusCode.NoContent)
                    }
                }
            val httpClient = HttpClient(engine)
            val availability =
                assertNotNull(
                    LyricsAvailabilityClient.createOrNull(
                        httpClient = httpClient,
                        baseUrl = "https://lyprio.test",
                        signingKeyBase64 = TEST_KEY_BASE64,
                        nowEpochSeconds = { TEST_TIMESTAMP },
                    ),
                )
            val lyrics = MlxBuilder().meta("KuGou").line(1_000, "Line").build()
            val fetcher =
                object : LyricsFetcher {
                    override suspend fun getLyrics(
                        title: String,
                        artist: String,
                        duration: Long?,
                        album: String?,
                        videoId: String?,
                        provider: LyricsProvider,
                    ): LyricsWithProvider? {
                        calls += provider
                        return if (provider == LyricsProvider.KUGOU) LyricsWithProvider(lyrics, "KuGou") else null
                    }
                }

            httpClient.use {
                val result =
                    LyricsRepository(
                        lyricsClient = fetcher,
                        lyricsTranslationClient = LyricsTranslationClient(httpClient),
                        lyricsAvailabilityClient = availability,
                    ).getLyrics(
                        videoId = "abcdefghijk",
                        title = "Title",
                        artist = "Artist",
                        duration = 180_000,
                        preferredProviders = listOf(LyricsProvider.LRCLIB, LyricsProvider.KUGOU),
                    )

                assertEquals("KuGou", result?.provider)
                assertEquals(listOf(LyricsProvider.LRCLIB, LyricsProvider.KUGOU), calls)
                assertEquals(2, requestCount)
            }
        }

    private fun verifySignature(
        timestamp: String?,
        signature: String?,
        body: Any,
    ) {
        assertEquals(TEST_TIMESTAMP.toString(), timestamp)
        val expected =
            DeviceCrypto
                .hmacSha256(TEST_KEY, "$timestamp\n${(body as TextContent).text}".encodeToByteArray())
                .joinToString("") { byte -> (byte.toInt() and 0xff).toString(16).padStart(2, '0') }
        assertEquals(expected, signature)
    }

    private companion object {
        const val TEST_TIMESTAMP = 1_800_000_000L
        const val TEST_KEY_BASE64 = "MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTIzNDU2Nzg5MDE="
        val TEST_KEY = "01234567890123456789012345678901".encodeToByteArray()
        val JSON_HEADERS = headersOf(HttpHeaders.ContentType, "application/json")
    }
}
