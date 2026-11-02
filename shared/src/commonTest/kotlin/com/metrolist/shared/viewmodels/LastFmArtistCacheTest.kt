package com.metrolist.shared.viewmodels

import com.metrolist.shared.api.lastfm.LastFM
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LastFmArtistCacheTest {
    private val dayMillis = 24 * 60 * 60 * 1_000L
    private val stalePhoto = "https://lastfm-img.freetls.fastly.net/i/u/ar0/stale"

    private fun lastFmClient(
        gallery: String,
        onRequest: () -> Unit = {},
    ) = HttpClient(
        MockEngine { request ->
            onRequest()
            when {
                request.url.host == "ws.audioscrobbler.com" -> {
                    respond("{}")
                }

                request.url.encodedPath.endsWith("/+images") -> {
                    respond(gallery)
                }

                else -> {
                    respond(
                        """<html lang="en"><p class="truncate-4-lines">New biography</p>""" +
                            """<a href="/music/Test+Artist/_/Only+Song"></a><!--${" ".repeat(10_000)}-->""",
                    )
                }
            }
        },
    )

    private suspend fun cacheHolding(
        now: Long,
        fetchedAtMillis: Long,
    ): Pair<LastFmArtistCache, () -> String> {
        var stored = "{}"
        val page = """<li class="image-list-item"><img src="$stalePhoto"></li>"""
        LastFmArtistCache({ stored }, { stored = it }, { fetchedAtMillis }, { "en" })
            .refresh("artist-id", "Test Artist", listOf("Only Song"), lastFmClient(page))
        return LastFmArtistCache({ stored }, { stored = it }, { now }, { "en" }) to { stored }
    }

    @Test
    fun recentArtistsAreServedWithoutFetching() =
        runTest {
            val (cache, _) = cacheHolding(now = 1_000, fetchedAtMillis = 1_000)
            var requests = 0

            cache.refresh("artist-id", "Test Artist", listOf("Only Song"), lastFmClient("") { requests++ })

            assertEquals(0, requests)
        }

    @Test
    fun aRefreshReplacesTheStoredArtistAndSurvivesARestart() =
        runTest {
            val (cache, stored) = cacheHolding(now = 2 * dayMillis, fetchedAtMillis = 1_000)
            val newPhoto = "https://lastfm-img.freetls.fastly.net/i/u/ar0/abc123"

            val page = """<li class="image-list-item"><img src="$newPhoto"></li>"""
            cache.refresh("artist-id", "Test Artist", listOf("Only Song"), lastFmClient(page))

            assertEquals(listOf(newPhoto), cache.get("artist-id")?.photos?.map(ArtistPhoto::url))
            assertEquals(cache.get("artist-id"), LastFmArtistCache(stored, {}, contentLanguage = { "en" }).get("artist-id"))
        }

    @Test
    fun aChallengedGalleryKeepsThePhotosAndRetriesNextTime() =
        runTest {
            val (cache, _) = cacheHolding(now = 2 * dayMillis, fetchedAtMillis = 1_000)
            var requests = 0
            val challenged = lastFmClient("<title>Client Challenge</title>") { requests++ }

            cache.refresh("artist-id", "Test Artist", listOf("Only Song"), challenged)
            val requestsAfterFirstRefresh = requests
            cache.refresh("artist-id", "Test Artist", listOf("Only Song"), challenged)

            assertEquals("New biography", cache.get("artist-id")?.summary)
            assertEquals(listOf(stalePhoto), cache.get("artist-id")?.photos?.map(ArtistPhoto::url))
            assertEquals(requestsAfterFirstRefresh * 2, requests)
        }

    @Test
    fun aChallengedOverviewUsesTheRenderedPage() =
        runTest {
            val previousLoader = LastFM.renderedPageLoader
            val client =
                HttpClient(
                    MockEngine { request ->
                        respond(if (request.url.host == "ws.audioscrobbler.com") "{}" else "<title>Client Challenge</title>")
                    },
                )
            try {
                LastFM.renderedPageLoader = { url ->
                    if (url.endsWith("/+images")) {
                        null
                    } else {
                        """<html lang="en"><p class="truncate-4-lines">Rendered biography</p>""" +
                            """<a href="/music/Test+Artist/_/Only+Song"></a><!--${" ".repeat(10_000)}-->"""
                    }
                }
                val cache = LastFmArtistCache({ "{}" }, {}, { 0L }, { "en" })

                cache.refresh("artist-id", "Test Artist", listOf("Only Song"), client)

                assertEquals("Rendered biography", cache.get("artist-id")?.summary)
            } finally {
                LastFM.renderedPageLoader = previousLoader
                client.close()
            }
        }

    @Test
    fun aFailedMatchLeavesNothingStored() =
        runTest {
            val cache = LastFmArtistCache({ "{}" }, {}, { 0L }, { "en" })

            cache.refresh("artist-id", "Test Artist", listOf("Unrelated Song"), lastFmClient(""))

            assertNull(cache.get("artist-id"))
        }

    @Test
    fun onlyTheMostRecentArtistsAreKept() =
        runTest {
            val cache = LastFmArtistCache({ "{}" }, {}, { 0L }, { "en" })
            val photo = """<li class="image-list-item"><img src="https://lastfm-img.freetls.fastly.net/i/u/ar0/abc123"></li>"""

            repeat(51) { cache.refresh("artist-$it", "Test Artist", listOf("Only Song"), lastFmClient(photo)) }

            assertNull(cache.get("artist-0"))
            assertEquals("New biography", cache.get("artist-50")?.summary)
        }

    @Test
    fun changingTheContentLanguageHidesTheOldBioAndRefetchesARecentEntry() =
        runTest {
            var stored = "{}"
            val page = """<li class="image-list-item"><img src="$stalePhoto"></li>"""
            LastFmArtistCache({ stored }, { stored = it }, { 0L }, { "en" })
                .refresh("artist-id", "Test Artist", listOf("Only Song"), lastFmClient(page))

            var requests = 0
            val german = LastFmArtistCache({ stored }, { stored = it }, { 1L }, { "de" })
            assertEquals(listOf(stalePhoto), german.get("artist-id")?.photos?.map(ArtistPhoto::url))
            assertNull(german.get("artist-id")?.summary)

            german.refresh("artist-id", "Test Artist", listOf("Only Song"), lastFmClient(page) { requests++ })

            assertEquals(true, requests > 0)
            assertNull(german.get("artist-id")?.summary)
            requests = 0
            german.refresh("artist-id", "Test Artist", listOf("Only Song"), lastFmClient(page) { requests++ })
            assertEquals(0, requests)
        }
}
