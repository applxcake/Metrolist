package com.metrolist.shared.spotifyimport

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import meow.nyx.spotlib.LogLevel
import meow.nyx.spotlib.SpotifyClient
import meow.nyx.spotlib.SpotifyConfig
import meow.nyx.spotlib.SpotifySession
import meow.nyx.spotlib.TrackItem
import meow.nyx.spotlib.canvasRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

class SpotifyImportTest {
    @Test
    fun `only one spotify import can run at once`() {
        assertTrue(SpotifyImportOperationGate.tryStart())
        try {
            assertFalse(SpotifyImportOperationGate.tryStart())
        } finally {
            SpotifyImportOperationGate.finish()
        }
        assertTrue(SpotifyImportOperationGate.tryStart())
        SpotifyImportOperationGate.finish()
    }

    @Test
    fun `session cookie parser returns only sp dc`() {
        assertEquals(
            "spotify-session-value",
            spotifySessionCookie("sp_t=device; sp_dc=spotify-session-value; other=value=with-equals"),
        )
        assertNull(spotifySessionCookie("sp_t=device; other=value"))
        assertNull(spotifySessionCookie("sp_dc="))
        assertNull(spotifySessionCookie(null))
    }

    @Test
    fun `spotify tracks become metadata import tracks`() {
        val tracks =
            SpotifyImportManager.tracksForImport(
                listOf(
                    TrackItem(
                        uri = "spotify:track:one",
                        name = "  Track title  ",
                        artists = listOf("Artist one", "Artist two"),
                    ),
                    TrackItem(uri = "spotify:track:blank", name = "  ", artists = listOf("Artist")),
                    TrackItem(uri = "spotify:episode:one", name = "Episode", type = "Episode"),
                    TrackItem(uri = "spotify:local:one", name = "Local song", isLocal = true),
                    TrackItem(uri = "spotify:track:blocked", name = "Blocked song", isPlayable = false),
                ),
            )

        assertEquals(
            listOf(SpotifyImportManager.ImportTrack("Track title", "Artist one, Artist two")),
            tracks,
        )
    }

    @Test
    fun `spotify session is saved restored refreshed and cleared only on logout or expiry`() =
        runBlocking {
            var stored = ""
            val tokenCount = AtomicInteger()
            val manager =
                SpotifyImportManager(
                    clientFactory = { spotifyClient(tokenCount) },
                    loadStoredSession = { stored },
                    saveStoredSession = { stored = it },
                )

            manager.authenticate("cookie-one")
            assertTrue(manager.isAuthenticated)
            assertEquals("cookie-one", Json.decodeFromString<SpotifySession>(stored).cookies["sp_dc"])
            assertEquals("access-1", Json.decodeFromString<SpotifySession>(stored).accessToken)

            manager.close()
            val restored =
                SpotifyImportManager(
                    clientFactory = { spotifyClient(tokenCount) },
                    loadStoredSession = { stored },
                    saveStoredSession = { stored = it },
                )
            assertTrue(restored.restorePersistedSession())
            assertTrue(restored.isAuthenticated)
            assertEquals("cookie-one", Json.decodeFromString<SpotifySession>(stored).cookies["sp_dc"])

            restored.logout()
            assertFalse(restored.isAuthenticated)
            assertEquals("", stored)

            stored = SpotifyImportManager.sessionJsonForTest(SpotifySession(cookies = mapOf("sp_dc" to "cookie-two")))
            val expired =
                SpotifyImportManager(
                    clientFactory = { spotifyClient(tokenCount, tokenStatus = HttpStatusCode.Unauthorized) },
                    loadStoredSession = { stored },
                    saveStoredSession = { stored = it },
                )
            assertFalse(expired.restorePersistedSession())
            assertEquals("", stored)

            stored =
                SpotifyImportManager.sessionJsonForTest(
                    SpotifySession(
                        cookies = mapOf("sp_dc" to "cookie-three"),
                        accessToken = "old-access",
                        accessTokenExpiresAtMs = 0,
                        clientToken = "client-token",
                        clientTokenFetchedAtMs = System.currentTimeMillis(),
                    ),
                )
            val refreshed =
                SpotifyImportManager(
                    clientFactory = { spotifyClient(tokenCount) },
                    loadStoredSession = { stored },
                    saveStoredSession = { stored = it },
                )
            assertTrue(refreshed.restorePersistedSession())
            assertEquals("access-3", Json.decodeFromString<SpotifySession>(stored).accessToken)
        }

    @Test
    fun `transient canvas failure keeps saved spotify session`() =
        runBlocking {
            val initial =
                SpotifyImportManager.sessionJsonForTest(
                    SpotifySession(
                        cookies = mapOf("sp_dc" to "cookie"),
                        accessToken = "access-token",
                        accessTokenExpiresAtMs = Long.MAX_VALUE,
                        clientToken = "client-token",
                        clientTokenFetchedAtMs = System.currentTimeMillis(),
                    ),
                )
            var stored = initial
            val manager =
                SpotifyImportManager(
                    clientFactory = { spotifyClient(transientCanvasFailure = true) },
                    loadStoredSession = { stored },
                    saveStoredSession = { stored = it },
                )
            assertTrue(manager.restorePersistedSession())

            assertNull(manager.fetchCanvasUrl("Beyonce Halo", "Beyonce"))
            assertEquals(initial, stored)
        }

    private fun spotifyClient(
        tokenCount: AtomicInteger = AtomicInteger(),
        tokenStatus: HttpStatusCode = HttpStatusCode.OK,
        transientCanvasFailure: Boolean = false,
    ): SpotifyClient =
        SpotifyClient.create(
            SpotifyConfig(
                engine =
                    MockEngine { request ->
                        when (request.url.host) {
                            "open.spotify.com" -> {
                                respond(
                                    """{"accessToken":"access-${tokenCount.incrementAndGet()}","accessTokenExpirationTimestampMs":9223372036854775807,"isAnonymous":false}""",
                                    tokenStatus,
                                    headersOf(HttpHeaders.ContentType, "application/json"),
                                )
                            }

                            "clienttoken.spotify.com" -> {
                                respond(
                                    """{"granted_token":{"token":"client-token"}}""",
                                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                                )
                            }

                            "api-partner.spotify.com" -> {
                                if (transientCanvasFailure) throw IOException("offline")
                                respond(pathfinderSearchResponse(), headers = headersOf(HttpHeaders.ContentType, "application/json"))
                            }

                            "spclient.wg.spotify.com" -> {
                                assertEquals(canvasRequest("spotify:track:matched").toHex(), request.body.toByteArray().toHex())
                                respond(canvasResponse("https://canvaz.scdn.co/video.mp4"))
                            }

                            else -> {
                                error("Unexpected host ${request.url.host}")
                            }
                        }
                    },
                logLevel = LogLevel.NONE,
            ),
        )

    private fun pathfinderSearchResponse(): String =
        """
        {
          "data": {
            "searchV2": {
              "topResultsV2": {
                "itemsV2": [
                  {"item": {"__typename": "TrackResponseWrapper", "data": {"uri": "spotify:track:matched", "name": "Beyoncé - Halo", "artists": {"items": [{"profile": {"name": "Beyoncé"}}]}}}}
                ]
              }
            }
          }
        }
        """.trimIndent()

    private fun canvasResponse(url: String): ByteArray {
        val canvas = field(2, url.encodeToByteArray())
        return field(1, canvas)
    }

    private fun field(
        tag: Int,
        value: ByteArray,
    ): ByteArray = byteArrayOf((tag shl 3 or 2).toByte(), value.size.toByte()) + value

    private fun Any.toByteArray(): ByteArray =
        when (this) {
            is ByteArray -> this
            is String -> encodeToByteArray()
            is OutgoingContent.ByteArrayContent -> bytes()
            is OutgoingContent.WriteChannelContent -> error("Unsupported streaming request body")
            is OutgoingContent.ReadChannelContent -> error("Unsupported streaming request body")
            is OutgoingContent.NoContent -> ByteArray(0)
            else -> error("Unsupported request body ${this::class}")
        }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}
