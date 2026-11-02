package com.metrolist.shared.api.lastfm

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LastFMArtistAudienceTest {
    @Test
    fun challengedArtistOverviewUsesRenderedPageForCatalogMatching() =
        runTest {
            val client = HttpClient(MockEngine { respond("<title>Client Challenge</title>") })
            try {
                val matched =
                    LastFM.getMatchedArtist(client, "Test Artist", listOf("Only Song")) { url ->
                        assertEquals("https://www.last.fm/music/Test+Artist", url)
                        """<p class="truncate-4-lines">Artist biography</p><a href="/tag/pop"></a>""" +
                            """<a href="/music/Test+Artist/_/Only+Song"></a><!--${" ".repeat(10_000)}-->"""
                    }
                assertEquals("Artist biography", matched?.page?.bio)
                assertEquals(listOf("pop"), matched?.page?.tags)
            } finally {
                client.close()
            }
        }

    @Test
    fun photoPageUrlComesFromTheImageFileName() {
        val hash = "0123456789abcdef0123456789abcdef"

        assertEquals(
            "https://www.last.fm/music/Sydney+Rose/+images/$hash",
            LastFM.photoPageUrl("Sydney Rose", "https://lastfm.freetls.fastly.net/i/u/ar0/$hash.jpg"),
        )
        assertEquals(null, LastFM.photoPageUrl("Sydney Rose", "https://example.com/photo.jpg"))
    }

    @Test
    fun challengedGalleryUsesRenderedPageWithoutFetchingTheOverview() =
        runTest {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        respond("<title>Client Challenge</title>")
                    },
                )
            try {
                val photos =
                    LastFM.getArtistPhotos(client, "Sydney Rose") { url ->
                        assertEquals("https://www.last.fm/music/Sydney+Rose/+images", url)
                        """<li class="image-list-item"><img src="https://lastfm-img.freetls.fastly.net/i/u/avatar170s/abc123"></li>"""
                    }
                assertEquals(listOf("https://lastfm-img.freetls.fastly.net/i/u/ar0/abc123"), photos)
                assertEquals(1, requests)
            } finally {
                client.close()
            }
        }

    @Test
    fun ordinaryGalleryDoesNotStartTheBrowser() =
        runTest {
            val html = """<li class="image-list-item"><img src="https://lastfm-img.freetls.fastly.net/i/u/avatar170s/abc123"></li>"""
            val client = HttpClient(MockEngine { respond(html) })
            try {
                assertEquals(
                    listOf("https://lastfm-img.freetls.fastly.net/i/u/ar0/abc123"),
                    LastFM.getArtistPhotos(client, "Sydney Rose") { error("Browser should not start") },
                )
            } finally {
                client.close()
            }
        }

    @Test
    fun browserTimeoutLeavesGalleryEmptyAndCancellationPropagates() =
        runTest {
            val client = HttpClient(MockEngine { respond("<title>Client Challenge</title>") })
            try {
                assertTrue(LastFM.getArtistPhotos(client, "Sydney Rose") { null }.isEmpty())
                assertFailsWith<CancellationException> {
                    LastFM.getArtistPhotos(client, "Sydney Rose") { throw CancellationException("Screen closed") }
                }
            } finally {
                client.close()
            }
        }

    @Test
    fun catalogMatchRequiresSharedTitles() {
        val youTube = listOf("Smells Like Teen Spirit (Remastered)", "Come As You Are", "Nevermind")

        assertTrue(LastFM.catalogsMatch(youTube, listOf("smells like teen spirit", "Come as You Are - 2021 Remaster")))
        assertFalse(LastFM.catalogsMatch(youTube, listOf("Smells Like Teen Spirit", "Unrelated Song")))
        assertTrue(LastFM.catalogsMatch(listOf("Only Single [feat. Someone]"), listOf("Only Single", "Other")))
        assertFalse(LastFM.catalogsMatch(youTube, emptyList()))
        assertFalse(LastFM.catalogsMatch(emptyList(), youTube))
    }

    @Test
    fun scrapedCatalogTitlesOnlyIncludeTheArtistsOwnTracksAndAlbums() {
        val html =
            """
            <a href="/music/Some+Artist/_/First+Song">
            <a href="/music/Some+Artist/Debut%3A+Album">
            <a href="/music/Some+Artist/+wiki">
            <a href="/music/Other+Artist/_/Not+Theirs">
            <a href="/music/Some+Artist">
            """.trimIndent()

        assertEquals(listOf("First Song", "Debut: Album"), LastFM.extractCatalogTitles(html, "Some Artist"))
    }

    @Test
    fun extractsGalleryPhotosFromCurrentImageHost() {
        val url = "https://lastfm-img.freetls.fastly.net/i/u/300x300/abc123.jpg"

        assertEquals(
            listOf("https://lastfm-img.freetls.fastly.net/i/u/ar0/abc123.jpg"),
            LastFM.extractGalleryPhotos("""<li class="image-list-item"><img src="$url"></li>"""),
        )
    }

    @Test
    fun parsesApiDataAndFallsBackToScrapedData() {
        val info =
            Json
                .parseToJsonElement(
                    """{"tags":{"tag":[{"name":"pop"},{"name":"dance"}]},"stats":{"listeners":"123"}}""",
                ).jsonObject

        assertEquals(
            LastFM.ArtistAudience(listOf("pop", "dance"), "123"),
            LastFM.parseArtistAudience(info, LastFM.ScrapedArtistPage(tags = listOf("fallback"), listeners = "456")),
        )
        assertEquals(
            LastFM.ArtistAudience(listOf("fallback"), "456"),
            LastFM.parseArtistAudience(null, LastFM.ScrapedArtistPage(tags = listOf("fallback"), listeners = "456")),
        )
    }

    @Test
    fun artistInfoRequestsTheContentLanguage() =
        runTest {
            var language: String? = null
            val client =
                HttpClient(
                    MockEngine { request ->
                        language = request.url.parameters["lang"]
                        respond("{}")
                    },
                )

            LastFM.getArtistInfo(client, "Test Artist", "de")

            assertEquals("de", language)
        }

    @Test
    fun contentLanguageTagsReduceToTheirPrimaryLanguage() {
        assertEquals("pt", LastFM.primaryLanguage("pt-BR"))
        assertEquals("zh", LastFM.primaryLanguage("zh_CN"))
        assertEquals("de", LastFM.primaryLanguage("DE"))
    }

    @Test
    fun scrapedBioIsOnlyUsedWhenThePageMatchesTheContentLanguage() {
        val page = LastFM.ScrapedArtistPage(bio = "English biography", language = "en")

        assertEquals("English biography", LastFM.parseArtistBio(null, page, "en"))
        assertEquals(null, LastFM.parseArtistBio(null, page, "de"))
        assertEquals(null, LastFM.parseArtistBio(null, page.copy(language = null), "de"))
    }

    @Test
    fun aMissingTranslationIsNotReplacedByTheScrapedBio() {
        val info = Json.parseToJsonElement("""{"bio":{"summary":" <a href=\"https://www.last.fm\">Read more on Last.fm</a>"}}""")

        assertEquals(
            null,
            LastFM.parseArtistBio(
                info.jsonObject,
                LastFM.ScrapedArtistPage(bio = "English biography", language = "en"),
                "de",
            ),
        )
    }

    @Test
    fun scrapedPageReportsItsOwnLanguage() =
        runTest {
            val html = """<html class="no-js" lang="pt-BR"><body><!--${" ".repeat(10_000)}--></body></html>"""
            val client = HttpClient(MockEngine { respond(html) })

            assertEquals("pt", LastFM.scrapeArtistPage(client, "Test Artist").language)
        }
}
