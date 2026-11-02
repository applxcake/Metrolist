package com.metrolist.shared.viewmodels

import com.metrolist.shared.api.lastfm.LASTFM_PLACEHOLDER_HASH
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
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
                        "{}"
                    }

                    request.url.encodedPath.endsWith("/+images") -> {
                        gallery()
                    }

                    else -> {
                        """<html lang="en"><p class="truncate-4-lines">Biography</p>""" +
                            """<a href="/music/Artist/_/Song"></a><!--${" ".repeat(10_000)}-->"""
                    }
                },
            )
        }
    }
}

class LastFmArtistCacheTest {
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
    fun challengedRefreshKeepsPhotosAndRetriesUntilTheGalleryReturns() =
        runTest {
            var now = 1L
            var gallery = ARTIST_GALLERY
            var requests = 0
            val cache = LastFmArtistCache({ "{}" }, {}, { now }, { "en" })
            lastFmArtistClient({ gallery }, { requests++ }).use { client ->
                cache.refresh("id", "Artist", listOf("Song"), client)
                now += DAY_MILLIS
                gallery = "<title>Client Challenge</title>"
                repeat(2) {
                    val before = requests
                    cache.refresh("id", "Artist", listOf("Song"), client)
                    assertTrue(requests > before)
                    assertEquals(listOf(ArtistPhoto(ARTIST_PHOTO)), cache.get("id")?.photos)
                }
                gallery = ARTIST_GALLERY.replace("ar0/photo", "ar0/new")
                cache.refresh("id", "Artist", listOf("Song"), client)
                assertEquals(listOf(ArtistPhoto(ARTIST_PHOTO.replace("ar0/photo", "ar0/new"))), cache.get("id")?.photos)
            }
        }

    @Test
    fun mismatchedArtistsAreNotStoredAndOldArtistsAreEvicted() =
        runTest {
            val cache = LastFmArtistCache({ "{}" }, {}, { 1L }, { "en" })
            lastFmArtistClient().use { client ->
                cache.refresh("unrelated", "Artist", listOf("Other"), client)
                assertNull(cache.get("unrelated"))
                repeat(51) { cache.refresh("$it", "Artist", listOf("Song"), client) }
                assertNull(cache.get("0"))
                assertEquals("Biography", cache.get("50")?.summary)
            }
        }

    @Test
    fun galleryMergesFallbackPhotosWithoutDuplicatesOrPlaceholders() =
        runTest {
            val fallback = "https://lastfm-img.freetls.fastly.net/i/u/ar0/avatar-fallback.jpg"
            val gallery =
                ARTIST_GALLERY + ARTIST_GALLERY.replace(ARTIST_PHOTO, fallback) +
                    ARTIST_GALLERY.replace("ar0/photo", "ar0/$LASTFM_PLACEHOLDER_HASH")
            val overview = """<img src="$fallback" ><a href="/music/Artist/_/Song"></a>""" + " ".repeat(10_000)
            HttpClient(
                MockEngine { request ->
                    respond(if (request.url.encodedPath.endsWith("/+images")) gallery else overview)
                },
            ).use { client ->
                val cache = LastFmArtistCache({ "{}" }, {}, { 1L }, { "en" })
                cache.refresh("id", "Artist", listOf("Song"), client)
                assertEquals(listOf(ArtistPhoto(ARTIST_PHOTO), ArtistPhoto(fallback)), cache.get("id")?.photos)
            }
        }
}
