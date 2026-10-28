package com.metrolist.shared.utils

import com.metrolist.innertubex.utils.YouTubeUrlParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class YouTubeUrlParsingTest {
    @Test
    fun parsesWatchUrlWithTimestamp() {
        val parsed = parseYouTubeUrl("https://www.youtube.com/watch?v=R93xV3v718s&t=143s")

        assertEquals("R93xV3v718s", assertIs<YouTubeUrlParser.ParsedUrl.Video>(parsed).id)
    }

    @Test
    fun parsesSupportedTimestampsAndRejectsMalformedOrOverflowingValues() {
        val url = "https://youtu.be/R93xV3v718s"
        assertEquals(143_000L, parseYouTubeStartPositionMs("$url?t=143s"))
        assertEquals(143_000L, parseYouTubeStartPositionMs("$url?start=143"))
        assertEquals(3_723_000L, parseYouTubeStartPositionMs("$url?t=1h2m3s"))
        assertEquals(120_000L, parseYouTubeStartPositionMs("$url#t=2m"))
        for (timestamp in listOf("-1", "bad", "1m2h", "9223372036854775807h", "9223372036854775807")) {
            assertEquals(0L, parseYouTubeStartPositionMs("$url?t=$timestamp"))
        }
        assertEquals(0L, parseYouTubeStartPositionMs("https://example.org/watch?v=R93xV3v718s&t=60"))
    }

    @Test
    fun rejectsLookalikeHost() {
        assertNull(parseYouTubeUrl("https://youtube.com.example/watch?v=R93xV3v718s"))
    }
}
