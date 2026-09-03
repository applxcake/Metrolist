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
    fun rejectsLookalikeHost() {
        assertNull(parseYouTubeUrl("https://youtube.com.example/watch?v=R93xV3v718s"))
    }
}
