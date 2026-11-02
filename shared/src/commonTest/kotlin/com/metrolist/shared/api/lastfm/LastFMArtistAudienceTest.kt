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
            HttpClient(MockEngine { respond("<title>Client Challenge</title>") }).use { client ->
                val matched =
                    LastFM.getMatchedArtist(client, "Test Artist", listOf("Only Song")) { url ->
                        assertEquals("https://www.last.fm/music/Test+Artist", url)
                        """<html lang="pt-BR"><p class="truncate-4-lines">Artist biography</p><a href="/tag/pop"></a>""" +
                            """<a href="/music/Test+Artist/_/Only+Song"></a><!--${" ".repeat(10_000)}-->"""
                    }
                assertEquals("Artist biography", matched?.page?.bio)
                assertEquals("pt", matched?.page?.language)
                assertEquals(listOf("pop"), matched?.page?.tags)
            }
        }

    @Test
    fun onlyChallengedGalleriesUseTheBrowser() =
        runTest {
            val gallery = """<li class="image-list-item"><img src="https://lastfm-img.freetls.fastly.net/i/u/avatar170s/abc123"></li>"""
            for (challenged in listOf(false, true)) {
                var renders = 0
                HttpClient(MockEngine { respond(if (challenged) "<title>Client Challenge</title>" else gallery) }).use { client ->
                    val photos =
                        LastFM.getArtistPhotos(client, "Sydney Rose") {
                            renders++
                            gallery
                        }
                    assertEquals(listOf("https://lastfm-img.freetls.fastly.net/i/u/ar0/abc123"), photos)
                    assertEquals(if (challenged) 1 else 0, renders)
                }
            }
        }

    @Test
    fun browserTimeoutLeavesGalleryEmptyAndCancellationPropagates() =
        runTest {
            HttpClient(MockEngine { respond("<title>Client Challenge</title>") }).use { client ->
                assertTrue(LastFM.getArtistPhotos(client, "Sydney Rose") { null }.isEmpty())
                assertFailsWith<CancellationException> {
                    LastFM.getArtistPhotos(client, "Sydney Rose") { throw CancellationException("Screen closed") }
                }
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

            client.use { LastFM.getArtistInfo(it, "Test Artist", "de") }

            assertEquals("de", language)
        }

    @Test
    fun biographyRequiresTheRequestedLanguageEvenWhenTheApiTranslationIsEmpty() {
        val emptyBio = Json.parseToJsonElement("""{"bio":{"summary":" <a>Read more on Last.fm</a>"}}""").jsonObject
        for (info in listOf(null, emptyBio)) {
            for (pageLanguage in listOf("de", "en", null)) {
                val page = LastFM.ScrapedArtistPage(bio = "Biography", language = pageLanguage)
                assertEquals(if (pageLanguage == "de") "Biography" else null, LastFM.parseArtistBio(info, page, "de"))
            }
        }
    }
}
