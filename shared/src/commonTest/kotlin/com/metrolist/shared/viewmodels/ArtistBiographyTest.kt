package com.metrolist.shared.viewmodels

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ArtistBiographyTest {
    @Test
    fun missingTranslationClearsTheArtistScreenBiographyAfterRefresh() =
        runTest {
            var language = "en"
            val cache = LastFmArtistCache({ "{}" }, {}, { 0L }, { language })
            val client =
                HttpClient(
                    MockEngine { request ->
                        respond(
                            when {
                                request.url.host == "ws.audioscrobbler.com" -> {
                                    "{}"
                                }

                                request.url.encodedPath.endsWith("/+images") -> {
                                    """<li class="image-list-item"><img src="https://lastfm-img.freetls.fastly.net/i/u/ar0/photo"></li>"""
                                }

                                else -> {
                                    """<html lang="en"><p class="truncate-4-lines">English biography</p>""" +
                                        """<a href="/music/Test+Artist/_/Only+Song"></a><!--${" ".repeat(10_000)}-->"""
                                }
                            },
                        )
                    },
                )
            try {
                cache.refresh("artist", "Test Artist", listOf("Only Song"), client)
                var state = ArtistViewModel.ArtistUiState().withLastFmData(cache.get("artist")!!)
                assertEquals("English biography", state.lastFmBio)

                language = "de"
                cache.refresh("artist", "Test Artist", listOf("Only Song"), client)
                state = state.withLastFmData(cache.get("artist")!!)
                assertNull(state.lastFmBio)
            } finally {
                client.close()
            }
        }
}
