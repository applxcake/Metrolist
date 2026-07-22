package com.metrolist.shared.api

import com.metrolist.shared.api.innertube.InnerTube
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlaylistBrowseIdTest {
    @Test
    fun prefixesRawYouTubePlaylistId() {
        assertEquals(
            "VLPLAtJIkhj_beD7LsfPnMsTJjl_O5wkNYVx",
            "PLAtJIkhj_beD7LsfPnMsTJjl_O5wkNYVx".toPlaylistBrowseId(),
        )
    }

    @Test
    fun keepsBrowsePlaylistId() {
        assertEquals(
            "VLPLAtJIkhj_beD7LsfPnMsTJjl_O5wkNYVx",
            "VLPLAtJIkhj_beD7LsfPnMsTJjl_O5wkNYVx".toPlaylistBrowseId(),
        )
    }

    @Test
    fun normalizesSpecialPlaylistIds() {
        assertEquals("VLLM", "LM".toPlaylistBrowseId())
        assertEquals("VLLM", "VLLM".toPlaylistBrowseId())
        assertEquals("LM:", "LM:".toPlaylistBrowseId())
        assertEquals("VLSE", "SE".toPlaylistBrowseId())
        assertEquals("VLSE", "VLSE".toPlaylistBrowseId())
        assertEquals("RDAMVMtest", "RDAMVMtest".toPlaylistBrowseId())
    }

    @Test
    fun failedBrowseDoesNotCreateGenericPlaylist() =
        runBlocking {
            val client =
                HttpClient(
                    MockEngine {
                        respond(
                            content = """{"error":{"code":400,"status":"INVALID_ARGUMENT"}}""",
                            status = HttpStatusCode.BadRequest,
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                ) {
                    install(ContentNegotiation) {
                        json(Json { ignoreUnknownKeys = true })
                    }
                }

            val result = YouTubeRepository(InnerTube(client)).getPlaylist("PLAtJIkhj_beD7LsfPnMsTJjl_O5wkNYVx")

            assertTrue(result.isEmpty())
            client.close()
        }
}
