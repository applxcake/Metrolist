package com.metrolist.shared.api.lyrics

import com.metrolist.shared.model.lyricsProviderLabel
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LyprioLyricsProviderTest {
    @Test
    fun signsSearchAndAcceptsCanonicalMlx() =
        runBlocking {
            val mlx =
                """
                {
                  "version": 2,
                  "provider": "LYPRIO",
                  "subprovider": "MUSIXMATCH",
                  "sourceFormat": "musixmatch-richsync",
                  "syncType": "word",
                  "song": {"title": "Never Gonna Give You Up", "artist": "Rick Astley"},
                  "lines": [{
                    "startMs": 1000,
                    "endMs": 2000,
                    "text": "Never gonna",
                    "words": [
                      {"text": "Never ", "startMs": 1000, "endMs": 1500},
                      {"text": "gonna", "startMs": 1500, "endMs": 2000}
                    ]
                  }]
                }
                """.trimIndent()
            val engine =
                MockEngine { request ->
                    val body = (request.body as TextContent).text
                    assertEquals("/v1/lyrics/search", request.url.encodedPath)
                    assertEquals(TEST_TIMESTAMP.toString(), request.headers["X-Lyprio-Timestamp"])
                    assertEquals(
                        request.headers[HttpHeaders.AcceptEncoding]?.contains("gzip"),
                        true,
                    )
                    assertEquals(
                        lyprioRequestSignature(TEST_KEY, TEST_TIMESTAMP.toString(), body),
                        request.headers["X-Lyprio-Signature"],
                    )
                    val query = Json.parseToJsonElement(body).jsonObject
                    assertEquals("Never Gonna Give You Up", query.getValue("title").jsonPrimitive.content)
                    assertEquals("Rick Astley", query.getValue("artist").jsonPrimitive.content)
                    assertEquals("212", query.getValue("duration").jsonPrimitive.content)
                    assertEquals("dQw4w9WgXcQ", query.getValue("videoId").jsonPrimitive.content)
                    assertNull(query["allSources"])
                    val response =
                        """{"results":[{"subprovider":"MUSIXMATCH","format":"mlx","syncType":"word","lyrics":""" +
                            Json.encodeToString(mlx) +
                            """}]}"""
                    respond(
                        response,
                        HttpStatusCode.OK,
                        headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val client = HttpClient(engine)

            client.use {
                val provider =
                    assertNotNull(
                        LyprioLyricsProvider.createOrNull(
                            httpClient = client,
                            baseUrl = "http://192.168.0.158:8084",
                            signingKeyBase64 = TEST_KEY_BASE64,
                            allowInsecureHttp = true,
                            nowEpochSeconds = { TEST_TIMESTAMP },
                        ),
                    )
                val lyrics =
                    assertNotNull(
                        provider.getLyrics(
                            title = "Never Gonna Give You Up",
                            artist = "Rick Astley",
                            duration = 212_900,
                            album = "Whenever You Need Somebody",
                            videoId = "dQw4w9WgXcQ",
                        ),
                    )
                assertEquals(mlx, lyrics)
                val document = MlxParser.parse(lyrics)
                assertEquals("Lyprio/MUSIXMATCH", lyricsProviderLabel("Lyprio", document))
                assertEquals("Local", lyricsProviderLabel("Local", document))
            }
        }

    @Test
    fun retriesCleanAutomaticMissWithAllSources() =
        runBlocking {
            val mlx =
                """
                {"version":2,"song":{},"lines":[{"startMs":1000,"text":"Found lyrics"}]}
                """.trimIndent()
            var requestCount = 0
            val client =
                HttpClient(
                    MockEngine { request ->
                        requestCount++
                        val query = Json.parseToJsonElement((request.body as TextContent).text).jsonObject
                        val allSources = query["allSources"]?.jsonPrimitive?.content == "true"
                        val response =
                            if (allSources) {
                                """{"results":[{"subprovider":"LRCLIB","format":"mlx","syncType":"line","lyrics":${Json.encodeToString(
                                    mlx,
                                )}}]}"""
                            } else {
                                """{"results":[]}"""
                            }
                        respond(
                            response,
                            HttpStatusCode.OK,
                            headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                )

            client.use {
                val provider =
                    assertNotNull(
                        LyprioLyricsProvider.createOrNull(
                            httpClient = client,
                            baseUrl = "https://lyrics.example",
                            signingKeyBase64 = TEST_KEY_BASE64,
                            nowEpochSeconds = { TEST_TIMESTAMP },
                        ),
                    )

                val lyrics = assertNotNull(provider.getLyrics("Song", "Artist", null))
                assertEquals(
                    "Found lyrics",
                    MlxParser
                        .parse(lyrics)
                        .lines
                        .single()
                        .text,
                )
                assertEquals(2, requestCount)
            }
        }

    @Test
    fun prefersWordSyncedResultOverEarlierUnsyncedResult() =
        runBlocking {
            val unsynced =
                """
                {"version":2,"song":{},"lines":[{"startMs":1000,"text":"Plain lyrics"}]}
                """.trimIndent()
            val wordSynced =
                """
                {"version":2,"song":{},"lines":[{"startMs":1000,"endMs":2000,"text":"Word lyrics","words":[{"text":"Word ","startMs":1000,"endMs":1500},{"text":"lyrics","startMs":1500,"endMs":2000}]}]}
                """.trimIndent()
            val response =
                """{"results":[{"subprovider":"PLAIN","format":"mlx","syncType":"unsynced","lyrics":${Json.encodeToString(
                    unsynced,
                )}},{"subprovider":"RICH","format":"mlx","syncType":"word","lyrics":${Json.encodeToString(wordSynced)}}]}"""
            val client =
                HttpClient(
                    MockEngine { request ->
                        val query = Json.parseToJsonElement((request.body as TextContent).text).jsonObject
                        assertEquals("true", query.getValue("allSources").jsonPrimitive.content)
                        respond(
                            response,
                            HttpStatusCode.OK,
                            headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                )

            client.use {
                val provider =
                    assertNotNull(
                        LyprioLyricsProvider.createOrNull(
                            httpClient = client,
                            baseUrl = "https://lyrics.example",
                            signingKeyBase64 = TEST_KEY_BASE64,
                            nowEpochSeconds = { TEST_TIMESTAMP },
                        ),
                    )
                val results = provider.getLyricsResults("Song", "Artist", null)
                assertEquals(2, results.size)
                assertTrue(
                    MlxParser
                        .parse(results.first())
                        .lines
                        .first()
                        .words
                        .orEmpty()
                        .isNotEmpty(),
                )
                assertEquals(
                    "Plain lyrics",
                    MlxParser
                        .parse(results.last())
                        .lines
                        .first()
                        .text,
                )
            }
        }

    @Test
    fun distinguishesCleanMissFromServerFailure() =
        runBlocking {
            suspend fun request(status: HttpStatusCode): String? {
                val client =
                    HttpClient(
                        MockEngine {
                            respond(
                                """{"results":[],"sources":[{"subprovider":"AMLL","status":"not_found"}]}""",
                                status,
                                headersOf(HttpHeaders.ContentType, "application/json"),
                            )
                        },
                    )
                return client.use {
                    val provider =
                        assertNotNull(
                            LyprioLyricsProvider.createOrNull(
                                httpClient = client,
                                baseUrl = "https://lyrics.example",
                                signingKeyBase64 = TEST_KEY_BASE64,
                                nowEpochSeconds = { TEST_TIMESTAMP },
                            ),
                        )
                    provider.getLyrics("Missing", "Nobody", null)
                }
            }

            assertNull(request(HttpStatusCode.NotFound))
            assertFailsWith<IllegalStateException> { request(HttpStatusCode.BadGateway) }
            Unit
        }

    @Test
    fun parsesCompactJsonLargerThanLegacyTextLineLimit() {
        val line =
            """{"startMs":1000,"endMs":2000,"text":"Never gonna give you up","words":[{"text":"Never ","startMs":1000,"endMs":1500},{"text":"gonna","startMs":1500,"endMs":2000}]}"""
        val mlx = """{"version":2,"song":{},"lines":[${List(120) { line }.joinToString()}]}"""

        assertTrue(mlx.length > 16 * 1024)
        assertEquals(120, MlxParser.parse(mlx).lines.size)
    }

    @Test
    fun rejectsCleartextOutsideDebugConfiguration() {
        val client = HttpClient(MockEngine { error("network must not be called") })
        client.use {
            assertNull(
                LyprioLyricsProvider.createOrNull(
                    httpClient = client,
                    baseUrl = "http://192.168.0.158:8084",
                    signingKeyBase64 = TEST_KEY_BASE64,
                ),
            )
        }
    }

    private companion object {
        const val TEST_TIMESTAMP = 1_800_000_000L
        const val TEST_KEY_BASE64 = "MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTIzNDU2Nzg5MDE="
        val TEST_KEY = "01234567890123456789012345678901".encodeToByteArray()
    }
}
