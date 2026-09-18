package dev.nyx.spotlib

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import meow.nyx.spotlib.LogLevel
import meow.nyx.spotlib.SpotifyClient
import meow.nyx.spotlib.SpotifyConfig
import meow.nyx.spotlib.SpotifySession
import meow.nyx.spotlib.canvasRequest
import meow.nyx.spotlib.canvasSearchTracks
import meow.nyx.spotlib.canvasTrackMatches
import meow.nyx.spotlib.canvasUrl
import meow.nyx.spotlib.fetchCanvasUrl
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CanvasTest {
    @Test
    fun `encodes a track URI and reads Canvas URL after unknown fields`() {
        assertEquals(
            "0a1c0a1a73706f746966793a747261636b3a313233343536373839303132",
            canvasRequest("spotify:track:123456789012").toHex(),
        )
        assertEquals(
            "https://canvaz.scdn.co/video.mp4",
            canvasUrl(byteArrayOf(0x08, 0x01) + canvasResponse("https://canvaz.scdn.co/video.mp4")),
        )
    }

    @Test
    fun `rejects malformed and untrusted Canvas URLs`() {
        assertNull(canvasUrl(byteArrayOf(0x0a, 0x7f)))
        assertNull(canvasUrl(canvasResponse("https://example.com/video.mp4")))
    }

    @Test
    fun `accepts only normalized matching Spotify recordings`() {
        val candidate =
            buildJsonObject {
                put("name", "Beyoncé - Halo")
                put("artists", buildJsonArray { add(buildJsonObject { put("name", "Beyoncé") }) })
            }
        assertTrue(canvasTrackMatches("Beyonce Halo", "Beyonce", candidate))
        assertFalse(canvasTrackMatches("Beyonce Halo", "Other Artist", candidate))
    }

    @Test
    fun `still parses Pathfinder top-result tracks`() {
        val tracks = canvasSearchTracks(Json.parseToJsonElement(pathfinderSearchResponse()).jsonObject)

        assertEquals("spotify:track:matched", tracks[0]["uri"]?.toString()?.trim('"'))
        assertTrue(canvasTrackMatches("Beyonce Halo", "Beyonce", tracks[0]))
        assertFalse(canvasTrackMatches("Beyonce Halo", "Other Artist", tracks[0]))
    }

    @Test
    fun `Canvas lookup uses authenticated Pathfinder search before canvaz request`() =
        runBlocking {
            val requests = mutableListOf<HttpRequestData>()
            val engine =
                MockEngine { request ->
                    requests += request
                    when (request.url.host) {
                        "api-partner.spotify.com" -> {
                            val body = request.body.toByteArray().decodeToString()
                            assertTrue(body.contains("searchSuggestions"))
                            assertTrue(body.contains("track:Beyonce Halo artist:Beyonce"))
                            respond(
                                pathfinderSearchResponse(),
                                headers = headersOf(HttpHeaders.ContentType, "application/json"),
                            )
                        }

                        "spclient.wg.spotify.com" -> {
                            assertEquals(canvasRequest("spotify:track:matched").toHex(), request.body.toByteArray().toHex())
                            respond(canvasResponse("https://canvaz.scdn.co/video.mp4"))
                        }

                        else -> {
                            error("Unexpected host ${request.url.host}")
                        }
                    }
                }
            val client =
                SpotifyClient
                    .create(SpotifyConfig(engine = engine, logLevel = LogLevel.NONE))
                    .attachSession(
                        SpotifySession(
                            accessToken = "access-token",
                            accessTokenExpiresAtMs = Long.MAX_VALUE,
                            clientToken = "client-token",
                            clientTokenFetchedAtMs = System.currentTimeMillis(),
                        ),
                    )

            assertEquals("https://canvaz.scdn.co/video.mp4", client.fetchCanvasUrl("Beyonce Halo", "Beyonce"))
            assertEquals(listOf("api-partner.spotify.com", "spclient.wg.spotify.com"), requests.map { it.url.host })
            assertFalse(requests.any { it.url.host == "api.spotify.com" })
        }

    @Test
    fun `matches primary artist when recording also credits a collaborator`() {
        val candidate =
            Json
                .parseToJsonElement(
                    """{"name":"Holding The Man","artists":{"items":[{"profile":{"name":"Spencer Sanders"}},{"profile":{"name":"Jesse Blake Rundle"}}]}}""",
                ).jsonObject
        assertTrue(canvasTrackMatches("Holding The Man", "Spencer Sanders", candidate))
        assertTrue(canvasTrackMatches("Holding The Man", "Spencer Sanders, Jesse Blake Rundle", candidate))
        assertFalse(canvasTrackMatches("Holding The Man", "Jesse Blake Rundle", candidate))
        assertFalse(canvasTrackMatches("Holding The Man", "Other Artist", candidate))
        assertFalse(canvasTrackMatches("Holding The Man - Live", "Spencer Sanders", candidate))
        assertFalse(canvasTrackMatches("Holding The Man", "", candidate))
    }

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

    private fun pathfinderSearchResponse(): String =
        """
        {
          "data": {
            "searchV2": {
              "topResultsV2": {
                "itemsV2": [
                  {"item": {"__typename": "TrackResponseWrapper", "data": {"uri": "spotify:track:matched", "name": "Beyoncé - Halo", "artists": {"items": [{"profile": {"name": "Beyoncé"}}]}}}},
                  {"item": {"__typename": "ArtistResponseWrapper", "data": {"uri": "spotify:artist:ignored"}}}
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

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}
