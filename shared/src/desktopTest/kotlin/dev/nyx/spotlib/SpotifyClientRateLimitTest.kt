package meow.nyx.spotlib

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SpotifyClientRateLimitTest {
    @Test
    fun libraryQueryRetries429AtMostTwice() =
        runBlocking {
            var calls = 0
            val client =
                SpotifyClient.create(
                    SpotifyConfig(
                        engine =
                            MockEngine {
                                calls++
                                if (calls < 3) {
                                    respond("", HttpStatusCode.TooManyRequests, headersOf("Retry-After", "0"))
                                } else {
                                    respond("""{"data":{}}""")
                                }
                            },
                        logLevel = LogLevel.NONE,
                    ),
                )
            client.use {
                client.attachSession(
                    SpotifySession(mapOf("sp_dc" to "own-cookie"), "access", Long.MAX_VALUE, "client", System.currentTimeMillis()),
                )
                assertEquals("{}", client.query("libraryV3", "hash", buildJsonObject {}).getValue("data").toString())
            }
            assertEquals(3, calls)
        }

    @Test
    fun rateLimitRetriesAreBoundedAndCanvasDoesNotWait() =
        runBlocking {
            var calls = 0
            val client =
                SpotifyClient.create(
                    SpotifyConfig(
                        engine =
                            MockEngine {
                                calls++
                                respond("", HttpStatusCode.TooManyRequests, headersOf("Retry-After", "0"))
                            },
                        logLevel = LogLevel.NONE,
                    ),
                )
            client.use {
                client.attachSession(
                    SpotifySession(mapOf("sp_dc" to "own-cookie"), "access", Long.MAX_VALUE, "client", System.currentTimeMillis()),
                )
                assertFailsWith<SpotifyException> { client.query("libraryV3", "hash", buildJsonObject {}) }
                assertEquals(3, calls)
                assertFailsWith<SpotifyException> { client.canvasQuery("canvas", "hash", buildJsonObject {}) }
                assertEquals(4, calls)
            }
        }
}
