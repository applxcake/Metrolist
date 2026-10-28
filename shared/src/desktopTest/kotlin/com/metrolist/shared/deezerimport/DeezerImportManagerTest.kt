package com.metrolist.shared.deezerimport

import com.metrolist.shared.playlistimport.ImportException
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DeezerImportManagerTest {
    @Test
    fun failedPagesRejectPartialPlaylistsAndFavorites() =
        runBlocking {
            for (id in listOf("liked", "playlist")) {
                for (failure in listOf("http", "api", "missing", "oversized")) {
                    var requests = 0
                    HttpClient(
                        MockEngine {
                            requests++
                            if (requests == 1) {
                                respond("""{"data":[{"title":"First"}],"next":"/next"}""")
                            } else {
                                when (failure) {
                                    "http" -> respond("", HttpStatusCode.BadGateway)
                                    "api" -> respond("""{"error":{}}""")
                                    "missing" -> respond("{}")
                                    else -> respond(" ".repeat(8 * 1024 * 1024 + 1))
                                }
                            }
                        },
                    ).use { client ->
                        DeezerImportManager { client }.use { manager ->
                            manager.authenticate("session")
                            assertFailsWith<ImportException> {
                                manager.loadPlaylist(DeezerImportManager.LoadedPlaylist(id, "Playlist", null, 2))
                            }
                            assertEquals(2, requests)
                        }
                    }
                }
            }
        }

    @Test
    fun successfulPaginationReturnsEveryPage() =
        runBlocking {
            var requests = 0
            HttpClient(
                MockEngine {
                    requests++
                    respond(
                        if (requests == 1) {
                            """{"data":[{"title":"First"}],"next":"/next"}"""
                        } else {
                            """{"data":[{"title":"Second"}]}"""
                        },
                    )
                },
            ).use { client ->
                DeezerImportManager { client }.use { manager ->
                    manager.authenticate("session")
                    val result = manager.loadPlaylist(DeezerImportManager.LoadedPlaylist("playlist", "Playlist", null, 2))
                    assertEquals(listOf("First", "Second"), result.tracks.map { it.title })
                }
            }
        }
}
