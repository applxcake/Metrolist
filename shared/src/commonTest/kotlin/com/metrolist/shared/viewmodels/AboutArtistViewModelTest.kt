package com.metrolist.shared.viewmodels

import com.metrolist.shared.api.lastfm.LASTFM_PLACEHOLDER_HASH
import com.metrolist.shared.api.lastfm.LastFM
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AboutArtistViewModelTest {
    @Test
    fun reopeningRetriesOfflineLoadsAndLanguageChangesClearTheBiography() =
        runTest {
            var online = false
            var language = "en"
            var requests = 0
            val client =
                HttpClient(MockEngine) {
                    engine {
                        dispatcher = StandardTestDispatcher(testScheduler)
                        addHandler { request ->
                            requests++
                            if (!online) error("Offline")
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
                        }
                    }
                }
            try {
                val viewModel =
                    AboutArtistViewModel(
                        "artist",
                        "Test Artist",
                        backgroundScope,
                        client,
                        LastFmArtistCache({ "{}" }, {}, { 0L }, { language }),
                    )
                viewModel.load(listOf("Only Song"))
                runCurrent()
                assertNull(
                    viewModel.uiState.value.lastFmData
                        ?.summary,
                )
                assertFalse(viewModel.uiState.value.isLoading)

                online = true
                viewModel.load(listOf("Only Song"))
                runCurrent()
                assertEquals(
                    "English biography",
                    viewModel.uiState.value.lastFmData
                        ?.summary,
                )
                val englishRequests = requests

                language = "de"
                viewModel.load(listOf("Only Song"))
                assertNull(
                    viewModel.uiState.value.lastFmData
                        ?.summary,
                )
                runCurrent()
                assertTrue(requests > englishRequests)
                assertNull(
                    viewModel.uiState.value.lastFmData
                        ?.summary,
                )
                assertFalse(viewModel.uiState.value.hasError)
            } finally {
                client.close()
            }
        }

    @Test
    fun inFlightLoadsAreDeduplicatedAndCancelledLanguageLoadsCanRetry() =
        runTest {
            var language = "en"
            var requests = 0
            var cancellations = 0
            val started = CompletableDeferred<Unit>()
            val client =
                HttpClient(MockEngine) {
                    engine {
                        dispatcher = StandardTestDispatcher(testScheduler)
                        addHandler {
                            requests++
                            started.complete(Unit)
                            try {
                                CompletableDeferred<Unit>().await()
                                respond("{}")
                            } finally {
                                cancellations++
                            }
                        }
                    }
                }
            try {
                val viewModel =
                    AboutArtistViewModel(
                        "artist",
                        "Test Artist",
                        backgroundScope,
                        client,
                        LastFmArtistCache({ "{}" }, {}, contentLanguage = { language }),
                    )
                viewModel.load(listOf("Only Song"))
                started.await()
                viewModel.load(listOf("Only Song"))
                runCurrent()
                assertEquals(1, requests)

                language = "de"
                viewModel.load(listOf("Only Song"))
                runCurrent()
                assertEquals(1, cancellations)
                assertEquals(2, requests)
                assertFalse(viewModel.uiState.value.hasError)
                backgroundScope.cancel()
                runCurrent()
                assertEquals(2, cancellations)
            } finally {
                client.close()
            }
        }

    @Test
    fun metadataAppearsBeforeTheGalleryFinishes() =
        runTest {
            val galleryStarted = CompletableDeferred<Unit>()
            val releaseGallery = CompletableDeferred<Unit>()
            val previousLoader = LastFM.renderedPageLoader
            val client =
                HttpClient(
                    MockEngine { request ->
                        when {
                            request.url.host == "ws.audioscrobbler.com" -> {
                                respond("{}")
                            }

                            request.url.encodedPath.endsWith("/+images") -> {
                                respond("<title>Client Challenge</title>")
                            }

                            else -> {
                                respond(
                                    """<html lang="en"><p class="truncate-4-lines">Artist biography</p><a href="/tag/pop"></a>""" +
                                        """<a href="/music/Test+Artist/_/Only+Song"></a><!--${" ".repeat(10_000)}-->""",
                                )
                            }
                        }
                    },
                )
            try {
                LastFM.renderedPageLoader = {
                    galleryStarted.complete(Unit)
                    releaseGallery.await()
                    """<li class="image-list-item"><img src="https://lastfm-img.freetls.fastly.net/i/u/avatar170s/abc123"></li>"""
                }
                val viewModel =
                    AboutArtistViewModel(
                        "artist-id",
                        "Test Artist",
                        backgroundScope,
                        client,
                        cache = LastFmArtistCache({ "{}" }, {}, contentLanguage = { "en" }),
                    )
                viewModel.load(listOf("Only Song"))
                galleryStarted.await()
                viewModel.uiState.first { it.lastFmData != null }

                assertFalse(viewModel.uiState.value.isLoading)
                assertEquals(
                    "Artist biography",
                    viewModel.uiState.value.lastFmData
                        ?.summary,
                )
                assertEquals(
                    listOf("pop"),
                    viewModel.uiState.value.lastFmData
                        ?.tags,
                )

                releaseGallery.complete(Unit)
                val loaded = viewModel.uiState.first { it.lastFmData?.photos?.isNotEmpty() == true }
                assertEquals(
                    listOf("https://lastfm-img.freetls.fastly.net/i/u/ar0/abc123"),
                    loaded.lastFmData?.photos?.map(ArtistPhoto::url),
                )
            } finally {
                backgroundScope.cancel()
                LastFM.renderedPageLoader = previousLoader
                client.close()
            }
        }

    @Test
    fun artistPhotosMergeGalleryAndFallbackSources() {
        assertEquals(
            listOf("gallery", "fallback"),
            mergeLastFmArtistPhotos(
                listOf("gallery", "", "https://example.com/$LASTFM_PLACEHOLDER_HASH.jpg"),
                listOf("gallery", "fallback"),
            ),
        )
    }
}
