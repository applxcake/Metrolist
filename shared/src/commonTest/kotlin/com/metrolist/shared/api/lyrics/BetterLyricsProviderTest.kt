package com.metrolist.shared.api.lyrics

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull

class BetterLyricsProviderTest {
    @Test
    fun utf8ResponsePreservesGermanUmlautsThroughTtmlAndMlx() =
        runBlocking {
            val ttml =
                """
                <tt xmlns="http://www.w3.org/ns/ttml"><body><div>
                    <p begin="1s" end="4s"><span begin="1s" end="2s">grünen </span><span begin="2s" end="3s">h&#252;geln </span><span begin="3s" end="4s">ÄÖÜ äö&#xFC; ß</span></p>
                </div></body></tt>
                """.trimIndent()
            val response = buildJsonObject { put("ttml", ttml) }.toString()
            val client = HttpClient(MockEngine { respond(response) })
            try {
                val lyrics = assertNotNull(BetterLyricsProvider(client).getLyrics("title", "artist", null))
                val line = LyricsUtils.parseLyrics(lyrics).single()
                assertEquals("grünen hügeln ÄÖÜ äöü ß", line.text)
                assertEquals(listOf("grünen", "hügeln", "ÄÖÜ äöü ß"), assertNotNull(line.words).map { it.text })
            } finally {
                client.close()
            }
        }

    @Test
    fun getLyricsDoesNotSwallowCancellation() {
        assertFailsWith<CancellationException> {
            runBlocking {
                val client =
                    HttpClient(
                        MockEngine {
                            throw CancellationException("cancelled")
                        },
                    )
                try {
                    BetterLyricsProvider(client).getLyrics("title", "artist", null)
                } finally {
                    client.close()
                }
            }
        }
    }

    @Test
    fun ttmlAttributeWhitespacePreservesWordTimingThroughMlx() {
        val ttml =
            """
            <tt xmlns = "http://www.w3.org/ns/ttml"><body><div>
                <p begin = "1s" end = "3s"><span begin = "1s" end = "1.5s">Hello </span><span begin = "2s" end = "3s">world &amp; friends</span></p>
            </div></body></tt>
            """.trimIndent()
        val document = MlxParser.parse(parseTtmlToMlx(ttml, "title", "artist", "test"))
        assertNotNull(document)
        val line = document.lines.single()
        assertEquals(1_000L, line.time)
        assertEquals(3_000L, line.endTime)
        val words = assertNotNull(line.words)
        assertEquals(listOf("Hello", "world & friends"), words.map { it.text })
        assertEquals(listOf(1.0, 2.0), words.map { it.startTime })
        assertEquals(listOf(1.5, 3.0), words.map { it.endTime })
    }

    @Test
    fun ttmlParserRejectsDoctypeAndExternalEntities() {
        val maliciousTtml =
            """
            <!DOCTYPE tt [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
            <tt xmlns="http://www.w3.org/ns/ttml"><body><div><p begin="0s" end="1s">&xxe;</p></div></body></tt>
            """.trimIndent()

        assertEquals("", parseTtmlToMlx(maliciousTtml, "title", "artist", "test"))
    }

    @Test
    fun retriesWithoutAlbumWhenAlbumScopedRequestReturnsNotFound() =
        runBlocking {
            val ttml =
                """
                <tt xmlns="http://www.w3.org/ns/ttml"><body><div>
                    <p begin="1s" end="3s"><span begin="1s" end="3s">Recovered</span></p>
                </div></body></tt>
                """.trimIndent()
            val seenAlbums = mutableListOf<String?>()
            val client =
                HttpClient(
                    MockEngine { request ->
                        val albumParam = request.url.parameters["al"]
                        seenAlbums += albumParam
                        if (albumParam != null) {
                            respond("", HttpStatusCode.NotFound)
                        } else {
                            respond(buildJsonObject { put("ttml", ttml) }.toString())
                        }
                    },
                )
            try {
                val lyrics = assertNotNull(BetterLyricsProvider(client).getLyrics("Song", "Artist", 180_000, "Song - Single"))
                assertEquals(listOf("Song - Single", null), seenAlbums)
                assertEquals("Recovered", LyricsUtils.parseLyrics(lyrics).single().text)
            } finally {
                client.close()
            }
        }
}
