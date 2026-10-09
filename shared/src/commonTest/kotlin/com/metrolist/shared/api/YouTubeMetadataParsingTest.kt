package com.metrolist.shared.api

import com.metrolist.shared.ui.utils.toLinkSegments
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class YouTubeMetadataParsingTest {
    @Test
    fun parsesClockDurationsButNotYears() {
        assertEquals(225L, parseDurationSeconds("3:45"))
        assertEquals(3_723L, parseDurationSeconds("1:02:03"))
        assertNull(parseDurationSeconds("2024"))
        assertNull(parseDurationSeconds("3:75"))
    }

    @Test
    fun extractsOnlyListQueryParameterFromCanonicalUrl() {
        assertEquals(
            "OLAK5uy_test",
            "https://music.youtube.com/playlist?list=OLAK5uy_test&si=tracking".playlistIdFromCanonicalUrl(),
        )
        assertNull("https://music.youtube.com/watch?v=video".playlistIdFromCanonicalUrl())
    }

    @Test
    fun parsesWikipediaAndCreativeCommonsLinksInDescription() {
        val input =
            "An iconic album. Wikipedia https://en.wikipedia.org/wiki/Test_Album " +
                "CC BY-SA 4.0 https://creativecommons.org/licenses/by-sa/4.0/"
        val segments = input.toLinkSegments()
        assertEquals(3, segments.size)
        assertEquals("An iconic album. ", segments[0].text)
        assertEquals(null, segments[0].url)
        assertEquals("Wikipedia", segments[1].text)
        assertEquals("https://en.wikipedia.org/wiki/Test_Album", segments[1].url)
        assertEquals("https://creativecommons.org/licenses/by-sa/4.0/", segments[2].url)
    }

    @Test
    fun parsesWikipediaUrlWithParenthesesCorrectly() {
        // Feel free to change the author and description for an English author if you find a similar case.
        val input =
            "Calcutta, pseudonimo di Edoardo D'Erme (Latina, 1989), è un cantautore. " +
                "(Wikipedia https://it.wikipedia.org/wiki/Calcutta_(cantante))"
        val segments = input.toLinkSegments()
        assertEquals(2, segments.size)
        assertEquals(
            "Calcutta, pseudonimo di Edoardo D'Erme (Latina, 1989), è un cantautore. ",
            segments[0].text,
        )
        assertEquals(null, segments[0].url)
        assertEquals("Wikipedia", segments[1].text)
        assertEquals("https://it.wikipedia.org/wiki/Calcutta_(cantante)", segments[1].url)
    }

    @Test
    fun preservesApostrophesInArtistWikipediaUrls() {
        // Feel free to change the author and description for an English author if you find a similar case.
        for (title in listOf("Gigi_D'Alessio", "Gigi_D’Agostino", "Nino_D%27Angelo")) {
            val url = "https://it.wikipedia.org/wiki/$title"
            val segments = "Artist biography. (Wikipedia $url)".toLinkSegments()
            assertEquals(2, segments.size, title)
            assertEquals("Artist biography. ", segments[0].text, title)
            assertEquals("Wikipedia", segments[1].text, title)
            assertEquals(url, segments[1].url, title)
        }
    }

    @Test
    fun preservesApostrophesAcrossUrlComponents() {
        val url = "https://example.org/O'Connor?artist=D'Angelo#D'Angelo"
        val segments = "Biography $url.".toLinkSegments()
        assertEquals(url, segments.single { it.url != null }.url)
        assertEquals(".", segments.last().text)
    }

    @Test
    fun excludesWrappingSingleQuotesFromUrlsWithApostrophes() {
        val url = "https://it.wikipedia.org/wiki/Gigi_D'Alessio"
        val segments = "'$url'".toLinkSegments()
        assertEquals(url, segments.single { it.url != null }.url)
        assertEquals("'", segments.last().text)
    }
}
