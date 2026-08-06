package com.metrolist.shared.api.lyrics

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class LyricsMultipleSpacesTest {
    @Test
    fun testMlxParserPreservesMultipleSpaces() {
        val mlx =
            """
            [meta]
            mlx_version=1.0
            lyric_source=Test

            [song]
            title=Test
            artist=Test

            [lyrics]
            [00:01.000~00:03.000]<00:01.000>Hello  <00:02.000><00:02.000>World   <00:03.000>
            """.trimIndent()

        val parsed = MlxParser.parse(mlx)
        assertNotNull(parsed)
        val line = parsed.lines.firstOrNull()
        assertNotNull(line)
        assertNotNull(line.words)
        assertEquals(2, line.words.size)
        // "Hello  " -> text should be "Hello ", hasTrailingSpace = true (1 space text + 1 trailing = 2 spaces)
        assertEquals("Hello ", line.words[0].text)
        assertEquals(true, line.words[0].hasTrailingSpace)
        // "World   " -> text should be "World  ", hasTrailingSpace = true (2 space text + 1 trailing = 3 spaces)
        assertEquals("World  ", line.words[1].text)
        assertEquals(true, line.words[1].hasTrailingSpace)
    }

    @Test
    fun testTtmlPreservesMultipleSpaces() {
        val ttml =
            """
            <tt xmlns="http://www.w3.org/ns/ttml">
                <body>
                    <div>
                        <p begin="00:01.000" end="00:05.000">
                            <span begin="00:01.000" end="00:02.000">Hello  </span>
                            <span begin="00:02.000" end="00:03.000">World   </span>
                        </p>
                    </div>
                </body>
            </tt>
            """.trimIndent()

        val mlx = parseTtmlToMlx(ttml, "Test", "Test", "Test")
        val parsed = MlxParser.parse(mlx)
        assertNotNull(parsed)
        val line = parsed.lines.firstOrNull()
        assertNotNull(line)
        assertNotNull(line.words)
        assertEquals(2, line.words.size)
        assertEquals("Hello ", line.words[0].text)
        assertEquals(true, line.words[0].hasTrailingSpace)
        assertEquals("World  ", line.words[1].text)
        assertEquals(true, line.words[1].hasTrailingSpace)
    }

    @Test
    fun testLyricsPlusPreservesMultipleSpaces() =
        runBlocking {
            val jsonResponse =
                """
                {
                    "type": "Word",
                    "lyrics": [
                        {
                            "time": 1000,
                            "duration": 4000,
                            "text": "Hello  World   ",
                            "syllabus": [
                                { "time": 1000, "duration": 1000, "text": "Hello  " },
                                { "time": 2000, "duration": 1000, "text": "World   " }
                            ]
                        }
                    ]
                }
                """.trimIndent()

            val client =
                HttpClient(
                    MockEngine {
                        respond(
                            content = jsonResponse,
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                )

            val provider = LyricsPlusProvider(client)
            val mlx = provider.getLyrics("Test", "Test", 180_000)
            assertNotNull(mlx)
            val parsed = MlxParser.parse(mlx)
            assertNotNull(parsed)
            val line = parsed.lines.firstOrNull()
            assertNotNull(line)
            assertNotNull(line.words)
            assertEquals(2, line.words.size)
            assertEquals("Hello ", line.words[0].text)
            assertEquals(true, line.words[0].hasTrailingSpace)
            assertEquals("World  ", line.words[1].text)
            assertEquals(true, line.words[1].hasTrailingSpace)
        }

    @Test
    fun testTtmlInterSpanSpacePreservation() {
        val ttml =
            """
            <tt xmlns="http://www.w3.org/ns/ttml">
                <body>
                    <div>
                        <p begin="00:01.000" end="00:05.000">
                            <span begin="00:01.000" end="00:02.000">due </span> <span begin="00:02.000" end="00:03.000">ming</span>
                        </p>
                    </div>
                </body>
            </tt>
            """.trimIndent()

        val mlx = parseTtmlToMlx(ttml, "Test", "Test", "Test")
        val parsed = MlxParser.parse(mlx)
        assertNotNull(parsed)
        val line = parsed.lines.firstOrNull()
        assertNotNull(line)
        assertNotNull(line.words)
        assertEquals(2, line.words.size)
        // "due " inside span + " " outside span = 2 spaces total -> text = "due ", hasTrailingSpace = true
        assertEquals("due ", line.words[0].text)
        assertEquals(true, line.words[0].hasTrailingSpace)
        assertEquals("ming", line.words[1].text)
        assertEquals(false, line.words[1].hasTrailingSpace)
    }
}
