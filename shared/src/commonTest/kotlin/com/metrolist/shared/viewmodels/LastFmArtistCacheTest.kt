package com.metrolist.shared.viewmodels

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val DAY_MILLIS = 24 * 60 * 60 * 1_000L
internal const val ARTIST_PHOTO = "https://lastfm-img.freetls.fastly.net/i/u/ar0/photo"
internal const val ARTIST_GALLERY = """<li class="image-list-item"><img src="$ARTIST_PHOTO"></li>"""

internal fun TestScope.lastFmArtistClient(
    gallery: suspend () -> String = { ARTIST_GALLERY },
    beforeRequest: () -> Unit = {},
) = HttpClient(MockEngine) {
    engine {
        dispatcher = StandardTestDispatcher(testScheduler)
        addHandler { request ->
            beforeRequest()
            respond(
                when {
                    request.url.host == "ws.audioscrobbler.com" -> {
                        val summary = if (request.url.parameters["lang"] == "en") "Biography" else ""
                        """{"artist":{"bio":{"summary":"$summary"},"stats":{"listeners":"123","playcount":"456"},"tags":{"tag":[{"name":"pop"}]},"similar":{"artist":[{"name":"Related artist"}]}}}"""
                    }

                    request.url.encodedPath.endsWith("/+images") -> {
                        gallery()
                    }

                    else -> {
                        """<html lang="${request.headers["Accept-Language"]}"><a href="/music/Artist/_/Song"></a></html>"""
                    }
                },
            )
        }
    }
}

class LastFmArtistCacheTest {
    @Test
    fun missingApiArtistAndHttp600PhotosStayEmptyForADayWithoutScrapingMetadata() =
        runTest {
            var requests = 0
            var stored = "{}"
            HttpClient(
                MockEngine { request ->
                    requests++
                    when (request.url.host) {
                        "ws.audioscrobbler.com" -> {
                            respond("""{"error":6,"message":"Artist not found"}""")
                        }

                        else -> {
                            assertTrue(request.url.encodedPath == "/music/Artist")
                            respond("Client Challenge", HttpStatusCode(600, "Challenge"))
                        }
                    }
                },
            ).use { client ->
                val cache = LastFmArtistCache({ stored }, { stored = it }, { 1L }, { "en" })
                cache.refresh("id", "Artist", listOf("Song"), client)
                assertEquals(LastFmArtistData(), cache.get("id"))
                LastFmArtistCache({ stored }, {}, { 1L }, { "en" }).refresh("id", "Artist", listOf("Song"), client)
                assertEquals(2, requests)
            }
        }

    @Test
    fun persistedArtistsRefreshOnExpiryOrLanguageChange() =
        runTest {
            var stored = "{}"
            var now = 1L
            var language = "en"
            var requests = 0

            fun cache() = LastFmArtistCache({ stored }, { stored = it }, { now }, { language })
            lastFmArtistClient(beforeRequest = { requests++ }).use { client ->
                cache().refresh("id", "Artist", listOf("Song"), client)
                val restored = cache()
                assertEquals(listOf(ArtistPhoto(ARTIST_PHOTO)), restored.get("id")?.photos)
                assertEquals("Biography", restored.get("id")?.summary)
                assertEquals("123", restored.get("id")?.listeners)
                assertEquals("456", restored.get("id")?.scrobbles)
                assertEquals(listOf("pop"), restored.get("id")?.tags)
                assertEquals(listOf("Related artist"), restored.get("id")?.similarArtists)
                val initialRequests = requests
                restored.refresh("id", "Artist", listOf("Song"), client)
                assertEquals(initialRequests, requests)
                now += DAY_MILLIS
                restored.refresh("id", "Artist", listOf("Song"), client)
                assertEquals(initialRequests * 2, requests)
                language = "de"
                assertNull(restored.get("id")?.summary)
                assertEquals(listOf(ArtistPhoto(ARTIST_PHOTO)), restored.get("id")?.photos)
                restored.refresh("id", "Artist", listOf("Song"), client)
                assertEquals(initialRequests * 3, requests)
                assertNull(restored.get("id")?.summary)
                restored.refresh("id", "Artist", listOf("Song"), client)
                assertEquals(initialRequests * 3, requests)
            }
        }

    @Test
    fun blockedAndEmptyGalleriesArePersistedUntilDailyExpiry() =
        runTest {
            var stored = "{}"
            var now = 1L
            var gallery = ARTIST_GALLERY
            var requests = 0

            fun cache() = LastFmArtistCache({ stored }, { stored = it }, { now }, { "en" })
            lastFmArtistClient({ gallery }, { requests++ }).use { client ->
                cache().refresh("id", "Artist", listOf("Song"), client)
                for (emptyGallery in listOf("<title>Client Challenge</title>", "<html></html>")) {
                    now += DAY_MILLIS
                    gallery = emptyGallery
                    cache().refresh("id", "Artist", listOf("Song"), client)
                    val before = requests
                    val restored = cache()
                    restored.refresh("id", "Artist", listOf("Song"), client)
                    assertEquals(before, requests)
                    assertEquals(emptyList(), restored.get("id")?.photos)
                    assertEquals("Biography", restored.get("id")?.summary)
                }
                now += DAY_MILLIS
                gallery = ARTIST_GALLERY
                val refreshed = cache()
                refreshed.refresh("id", "Artist", listOf("Song"), client)
                assertEquals(listOf(ArtistPhoto(ARTIST_PHOTO)), refreshed.get("id")?.photos)
            }
        }

    @Test
    fun mismatchedArtistsBackOffAndOldArtistsAreEvicted() =
        runTest {
            val cache = LastFmArtistCache({ "{}" }, {}, { 1L }, { "en" })
            lastFmArtistClient().use { client ->
                cache.refresh("unrelated", "Artist", listOf("Other"), client)
                assertEquals(LastFmArtistData(), cache.get("unrelated"))
                repeat(51) { cache.refresh("$it", "Artist", listOf("Song"), client) }
                assertNull(cache.get("0"))
                assertEquals("Biography", cache.get("50")?.summary)
            }
        }

    @Test
    fun cancelledGalleryCanReloadAfterChangingLanguage() =
        runTest {
            var stored = "{}"
            var language = "en"
            var cancel = false
            val cache = LastFmArtistCache({ stored }, { stored = it }, { 1L }, { language })
            lastFmArtistClient({
                if (cancel) throw CancellationException("Screen closed")
                ARTIST_GALLERY
            }).use { client ->
                cache.refresh("id", "Artist", listOf("Song"), client)
                language = "de"
                cancel = true
                assertFailsWith<CancellationException> { cache.refresh("id", "Artist", listOf("Song"), client) }
                cancel = false
                val restored = LastFmArtistCache({ stored }, {}, { 1L }, { language })
                restored.refresh("id", "Artist", listOf("Song"), client)
                assertEquals(listOf(ArtistPhoto(ARTIST_PHOTO)), restored.get("id")?.photos)
            }
        }

    @Test
    fun refreshFetchesOnlyMetadataOverviewAndFirstPhotoPage() =
        runTest {
            val urls = mutableListOf<String>()
            HttpClient(
                MockEngine { request ->
                    urls += request.url.toString()
                    respond(
                        when {
                            request.url.host == "ws.audioscrobbler.com" -> "{}"
                            request.url.encodedPath.endsWith("/+images") -> ARTIST_GALLERY
                            else -> """<html lang="en"><p class="truncate-4-lines">Biography</p><a href="/music/Artist/_/Song"></a>"""
                        },
                    )
                },
            ).use { client ->
                val cache = LastFmArtistCache({ "{}" }, {}, { 1L }, { "en" })
                assertTrue(urls.isEmpty())
                cache.refresh("id", "Artist", listOf("Song"), client)
                assertEquals(3, urls.size)
                assertTrue(urls[0].contains("method=artist.getInfo"))
                assertEquals("https://www.last.fm/music/Artist", urls[1])
                assertEquals("https://www.last.fm/music/Artist/+images", urls[2])
                assertEquals(listOf(ArtistPhoto(ARTIST_PHOTO)), cache.get("id")?.photos)
            }
        }
}
