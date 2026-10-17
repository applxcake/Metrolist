package com.metrolist.shared.api.lyrics

import com.metrolist.shared.model.LyricsTimingKind
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class LyricsPlusProviderTest {
    @Test
    fun preservesSyllablesBackgroundAndRomanizationRegardlessOfTypeLabel() =
        runBlocking {
            for (type in listOf("\"Word\"", "\"syllable\"", "\"Line\"", "null")) {
                val response =
                    """
                    {
                      "type": $type,
                      "lyrics": [{
                        "time": 1000, "duration": 2000, "text": "Hello world",
                        "syllabus": [
                          {"time": 1000, "duration": 700, "text": "Hello "},
                          {"time": 2000, "duration": 1000, "text": "world"},
                          {"time": 2200, "duration": 500, "text": "echo", "isBackground": true}
                        ],
                        "transliteration": {
                          "text": "Hallo Welt",
                          "syllabus": [
                            {"time": 1000, "duration": 700, "text": "Hallo "},
                            {"time": 2000, "duration": 1000, "text": "Welt"}
                          ]
                        }
                      }]
                    }
                    """.trimIndent()
                HttpClient(
                    MockEngine { request ->
                        assertEquals("/v2/lyrics/get", request.url.encodedPath)
                        assertEquals("213", request.url.parameters["duration"])
                        respond(response)
                    },
                ).use { client ->
                    val mlx = assertNotNull(LyricsPlusProvider(client).getLyrics("Song", "Artist", 213_000, "video"))
                    val lines = LyricsUtils.parseLyrics(mlx)
                    assertEquals(LyricsTimingKind.WORD_SYNCED, lyricsTimingKind(lines), type)
                    val line = lines.single()
                    val words = assertNotNull(line.words)
                    assertEquals(listOf("Hello", "world", "echo"), words.map { it.text })
                    assertEquals(listOf(1.0, 2.0, 2.2), words.map { it.startTime })
                    assertEquals(listOf(1.7, 3.0, 2.7), words.map { it.endTime })
                    assertTrue(words.first().hasTrailingSpace)
                    assertTrue(words.last().isBackground)
                    assertEquals(listOf("Hallo", "Welt"), line.romanizedWords?.map { it.text })
                    assertEquals(listOf(1.7, 3.0), line.romanizedWords?.map { it.endTime })
                }
            }
        }

    @Test
    fun doesNotInventWordTimingForLineOrUntimedSyllables() =
        runBlocking {
            for (syllabus in listOf("null", "[]", "[{\"text\":\"Hello world\"}]")) {
                HttpClient(
                    MockEngine {
                        respond("""{"type":"Word","lyrics":[{"time":1000,"duration":2000,"text":"Hello world","syllabus":$syllabus}]}""")
                    },
                ).use { client ->
                    val mlx = assertNotNull(LyricsPlusProvider(client).getLyrics("Song", "Artist", null))
                    val lines = LyricsUtils.parseLyrics(mlx)
                    assertEquals(LyricsTimingKind.LINE_SYNCED, lyricsTimingKind(lines))
                    assertEquals("Hello world", lines.single().text)
                }
            }
        }
}
