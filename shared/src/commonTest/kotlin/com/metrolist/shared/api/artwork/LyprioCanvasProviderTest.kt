package com.metrolist.shared.api.artwork

import com.metrolist.shared.api.lyrics.lyprioRequestSignature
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class LyprioCanvasProviderTest {
    @Test
    fun `signs search and returns trusted Spotify and Apple Music canvases`() =
        runBlocking {
            val client =
                HttpClient(
                    MockEngine { request ->
                        val body = (request.body as TextContent).text
                        assertEquals("/v1/canvas/search", request.url.encodedPath)
                        assertEquals(TEST_TIMESTAMP.toString(), request.headers["X-Lyprio-Timestamp"])
                        assertEquals(
                            lyprioRequestSignature(TEST_KEY, TEST_TIMESTAMP.toString(), body),
                            request.headers["X-Lyprio-Signature"],
                        )
                        val query = Json.parseToJsonElement(body).jsonObject
                        assertEquals("Song", query.getValue("title").jsonPrimitive.content)
                        assertEquals("Artist", query.getValue("artist").jsonPrimitive.content)
                        assertEquals("212", query.getValue("duration").jsonPrimitive.content)
                        assertEquals("video-id", query.getValue("videoId").jsonPrimitive.content)
                        respond(
                            """{"results":[{"subprovider":"SPOTIFY","type":"VIDEO_LOOPING_RANDOM","url":"https://canvaz.scdn.co/canvas.mp4"},{"subprovider":"APPLE_MUSIC","type":"motionSquareVideo1x1","url":"https://mvod.itunes.apple.com/default.m3u8"}]}""",
                            HttpStatusCode.OK,
                            headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                )

            client.use {
                val provider =
                    assertNotNull(
                        LyprioCanvasProvider.createOrNull(
                            httpClient = client,
                            baseUrl = "https://lyrics.example",
                            signingKeyBase64 = TEST_KEY_BASE64,
                            nowEpochSeconds = { TEST_TIMESTAMP },
                        ),
                    )
                assertEquals(
                    LyprioCanvasUrls(
                        spotify = "https://canvaz.scdn.co/canvas.mp4",
                        appleMusic = "https://mvod.itunes.apple.com/default.m3u8",
                    ),
                    provider.getCanvases("Song", "Artist", 212_900, "Album", "video-id"),
                )
            }
        }

    @Test
    fun `rejects untrusted canvas URLs and treats not found as empty`() =
        runBlocking {
            suspend fun request(
                status: HttpStatusCode,
                response: String,
            ): LyprioCanvasUrls {
                val client =
                    HttpClient(
                        MockEngine {
                            respond(response, status, headersOf(HttpHeaders.ContentType, "application/json"))
                        },
                    )
                return client.use {
                    assertNotNull(
                        LyprioCanvasProvider.createOrNull(
                            httpClient = client,
                            baseUrl = "https://lyrics.example",
                            signingKeyBase64 = TEST_KEY_BASE64,
                            nowEpochSeconds = { TEST_TIMESTAMP },
                        ),
                    ).getCanvases("Song", "Artist", null)
                }
            }

            assertEquals(
                LyprioCanvasUrls(),
                request(
                    HttpStatusCode.OK,
                    """{"results":[{"subprovider":"SPOTIFY","url":"https://example.com/canvas.mp4"},{"subprovider":"APPLE_MUSIC","url":"http://mvod.itunes.apple.com/default.m3u8"}]}""",
                ),
            )
            assertEquals(LyprioCanvasUrls(), request(HttpStatusCode.NotFound, ""))
        }

    @Test
    fun `rejects cleartext outside debug configuration`() {
        val client = HttpClient(MockEngine { error("network must not be called") })
        client.use {
            assertNull(
                LyprioCanvasProvider.createOrNull(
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
