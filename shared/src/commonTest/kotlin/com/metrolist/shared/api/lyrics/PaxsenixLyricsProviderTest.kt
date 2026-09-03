package com.metrolist.shared.api.lyrics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PaxsenixLyricsProviderTest {
    @Test
    fun enhancedLrcBackgroundFollowingALineStaysWithThatLine() {
        val mlx =
            paxsenixLyricsJsonToMlx(
                jsonText =
                    """
                    {
                      "elrcMultiPerson": "[00:01.00]<00:01.00>Lead <00:02.00>end\n[bg: <00:01.25>Background<00:02.25>]\n[00:03.00]<00:03.00>Next<00:04.00>"
                    }
                    """.trimIndent(),
                title = "Title",
                artist = "Artist",
            )

        val lines = assertNotNull(mlx?.let(LyricsUtils::parseMlxDocument)).lines
        assertEquals(2, lines.size)
        assertTrue(lines[0].words.orEmpty().any { it.isBackground && it.text == "Background" })
        assertTrue(lines[1].words.orEmpty().none { it.isBackground })
    }

    @Test
    fun explicitlyMarkedBackgroundLineIsMergedIntoTheLeadLine() {
        val mlx =
            paxsenixLyricsJsonToMlx(
                jsonText =
                    """
                    {
                      "content": [
                        {
                          "timestamp": 0,
                          "endtime": 5000,
                          "text": [{"text": "Lead", "timestamp": 0, "endtime": 5000}]
                        },
                        {
                          "timestamp": 1000,
                          "endtime": 6000,
                          "background": true,
                          "text": [{"text": "Background", "timestamp": 1000, "endtime": 6000}]
                        }
                      ]
                    }
                    """.trimIndent(),
                title = "Title",
                artist = "Artist",
            )

        val line = assertNotNull(mlx?.let(LyricsUtils::parseMlxDocument)).lines.single()
        assertEquals("Lead", line.text)
        assertTrue(line.words.orEmpty().any { it.isBackground && it.text == "Background" })
    }
}
