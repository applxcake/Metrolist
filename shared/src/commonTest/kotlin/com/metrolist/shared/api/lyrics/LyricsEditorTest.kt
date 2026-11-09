package com.metrolist.shared.api.lyrics

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LyricsEditorTest {
    private val raw =
        """
        {
          "version": 2,
          "custom": {
            "keep": true
          },
          "source": {
            "name": "Provider",
            "copyright": "Notice"
          },
          "song": {
            "title": "Song"
          },
          "agents": {
            "v1": {
              "name": "Singer"
            }
          },
          "parts": [
            {
              "name": "Verse",
              "startMs": 1234
            }
          ],
          "lines": [
            {
              "startMs": 1234,
              "endMs": 3000,
              "text": "Hello world",
              "agent": "v1",
              "part": 0,
              "custom": 42,
              "words": [
                {
                  "text": "Hello ",
                  "startMs": 1234,
                  "endMs": 2100,
                  "syllables": [
                    {
                      "startMs": 1234,
                      "endMs": 1800
                    }
                  ]
                },
                {
                  "text": "world",
                  "startMs": 2100,
                  "endMs": 3000
                }
              ],
              "backgroundWords": [
                {
                  "text": "Hey",
                  "startMs": 1500,
                  "endMs": 1900
                }
              ],
              "translatedText": "Bonjour",
              "romanizedText": "Hello",
              "romanizedWords": [
                {
                  "text": "Hello",
                  "startMs": 1234,
                  "endMs": 3000
                }
              ]
            },
            {
              "startMs": 4000,
              "text": ""
            },
            {
              "startMs": 5000,
              "text": "Last"
            }
          ]
        }
        """.trimIndent()

    @Test
    fun unchangedJsonRoundTripPreservesEveryFieldAndSubCentisecond() {
        val editor = LyricsEditor(raw)
        assertEquals("[00:01.234] Hello world\n[00:04.00] \n[00:05.00] Last", editor.current.text)
        editor.edit(editor.current.text, 12)
        assertEquals(Json.parseToJsonElement(raw), Json.parseToJsonElement(editor.current.json))
        assertFalse(editor.canUndo)
    }

    @Test
    fun changingOnlyTimestampShiftsAllWordAndSyllableTiming() {
        val editor = LyricsEditor(raw)
        editor.edit(editor.current.text.replace("01.234", "01.734"), 0)
        val line =
            editor.current.document
                .getValue("lines")
                .jsonArray[0]
                .jsonObject
        assertEquals(JsonPrimitive(1734), line["startMs"])
        assertEquals(JsonPrimitive(3500), line["endMs"])
        assertEquals(JsonPrimitive(1734), line.getValue("words").jsonArray[0].jsonObject["startMs"])
        assertEquals(JsonPrimitive(2000), line.getValue("backgroundWords").jsonArray[0].jsonObject["startMs"])
        assertEquals(JsonPrimitive(1734), line.getValue("romanizedWords").jsonArray[0].jsonObject["startMs"])
        assertEquals(
            JsonPrimitive(2300),
            line
                .getValue("words")
                .jsonArray[0]
                .jsonObject
                .getValue("syllables")
                .jsonArray[0]
                .jsonObject["endMs"],
        )
        assertEquals(JsonPrimitive("Bonjour"), line["translatedText"])
    }

    @Test
    fun textChangesUseLineTimingAndPreserveOtherLinesAndBackground() {
        val editor = LyricsEditor(raw)
        editor.edit(editor.current.text.replace("Hello world", "New words"), 0)
        val original =
            Json
                .parseToJsonElement(raw)
                .jsonObject
                .getValue("lines")
                .jsonArray
        val lines =
            editor.current.document
                .getValue("lines")
                .jsonArray
        val line = lines[0].jsonObject
        assertFalse("words" in line)
        assertFalse("romanizedWords" in line)
        assertFalse("translatedText" in line)
        assertEquals(original[0].jsonObject["backgroundWords"], line["backgroundWords"])
        assertEquals(original[0].jsonObject["custom"], line["custom"])
        assertEquals(original.drop(1), lines.drop(1))
    }

    @Test
    fun insertDeleteAndUndoKeepOriginalObjectsAttached() {
        val editor = LyricsEditor(raw)
        val original = editor.current
        editor.edit("[00:00.00] Intro\n" + original.text, 0)
        assertEquals(
            original.document.getValue("lines").jsonArray,
            editor.current.document
                .getValue("lines")
                .jsonArray
                .drop(1),
        )
        editor.deleteLines()
        assertEquals(original.document, editor.current.document)
        editor.undo()
        assertTrue(editor.current.text.startsWith("[00:00.00] Intro"))
        editor.undo()
        assertEquals(original, editor.current)
        editor.redo()
        editor.edit(editor.current.text + "\n[00:06.00] End", 0)
        assertFalse(editor.canRedo)
    }

    @Test
    fun invalidTimestampRetainsTextAndSourceUntilCorrected() {
        val editor = LyricsEditor(raw)
        val original = editor.current
        editor.edit(original.text.replace("01.234", "99.bad"), 10)
        assertEquals(listOf(0), editor.current.errors)
        assertEquals(original.document, editor.current.document)
        editor.shift(500)
        assertTrue("99.bad" in editor.current.text)
        val recovered = LyricsEditor(editor.current.json)
        recovered.edit(editor.current.text, 10)
        recovered.edit(recovered.current.text.replace("99.bad", "01.234"), 10)
        assertEquals(original.document, recovered.current.document)
        editor.undo()
        assertEquals(original, editor.current)
    }

    @Test
    fun selectionAndCursorControlsOnlyChangeTheirLines() {
        val editor = LyricsEditor(raw)
        val original = editor.current
        val second = original.text.indexOf('\n') + 1
        val third = original.text.lastIndexOf('\n') + 1
        editor.edit(original.text, second, third)
        editor.shift(500)
        assertTrue("[00:04.50] " in editor.current.text)
        assertTrue(editor.current.text.startsWith("[00:01.234]"))
        assertTrue(editor.current.text.endsWith("[00:05.00] Last"))
        editor.timestamp(4250)
        assertTrue("[00:04.25] " in editor.current.text)
        editor.shift(-5000, all = true)
        assertTrue(
            editor.current.document
                .getValue("lines")
                .jsonArray
                .all {
                    it.jsonObject
                        .getValue("startMs")
                        .toString()
                        .toLong() >= 0
                },
        )
    }

    @Test
    fun shiftClampsTheWholeSelectionToPreserveRelativeTiming() {
        val editor = LyricsEditor(raw)
        editor.shift(-5000, all = true)
        val lines =
            editor.current.document
                .getValue("lines")
                .jsonArray
        assertEquals(JsonPrimitive(0), lines[0].jsonObject["startMs"])
        assertEquals(JsonPrimitive(2766), lines[1].jsonObject["startMs"])
        assertEquals(JsonPrimitive(3766), lines[2].jsonObject["startMs"])
    }

    @Test
    fun anEarlierBackgroundVocalCannotBeClippedByManualTimestampEdits() {
        val editor =
            LyricsEditor(
                """
                {"version":2,"lines":[{"startMs":1000,"text":"Main",
                  "backgroundWords":[{"text":"Hey","startMs":500,"endMs":1000}]}]}
                """.trimIndent(),
            )
        val original = editor.current
        editor.edit("[00:00.00] Main", 0)
        assertEquals(listOf(0), editor.current.errors)
        assertEquals(original.document, editor.current.document)
        assertEquals(original.json, editor.current.recoveryJson)
    }

    @Test
    fun emptyEditorAndImportKeepUndoAndRejectInvalidJson() {
        val editor = LyricsEditor("")
        assertEquals("", editor.current.text)
        editor.shift(500)
        assertFalse(editor.canUndo)
        editor.timestamp(1234)
        assertEquals("[00:01.234] ", editor.current.text)
        editor.edit(editor.current.text + "My lyric", 0)
        val before = editor.current
        assertFalse(editor.import("{bad json"))
        assertEquals(before, editor.current)
        assertTrue(editor.import("[offset:500]\n[00:01.00] Imported"))
        assertEquals("[00:01.50] Imported", editor.current.text)
        editor.undo()
        assertEquals(before, editor.current)
    }

    @Test
    fun legacyConversionRetainsTimingMetadataAndTranslations() {
        val raw =
            """
            [meta]
            mlx_version=1.0
            lyric_source=Provider
            ignore_retiming=true
            [song]
            title=Song
            [agents]
            v1=person,Singer
            [lyrics]
            [00:01.000~00:02.000|v1]<00:01.000>Hello<00:02.000> [bg:Hey]
            [translatedLyrics]
            [00:01.000]Bonjour
            """.trimIndent()
        val original = MlxParser.parse(raw)
        val result = MlxParser.parse(LyricsEditor(raw).current.json)
        assertEquals(
            original.lines.map { it.copy(words = it.words?.filterNot { word -> word.isBackground && word.isLineTimed }) },
            result.lines.map {
                it.copy(
                    words =
                        it.words?.filterNot { word ->
                            word.isBackground &&
                                word.isLineTimed
                        },
                )
            },
        )
        assertTrue(
            result.lines
                .single()
                .words
                .orEmpty()
                .any { it.isBackground && it.isLineTimed },
        )
        assertEquals(original.song, result.song)
        assertEquals(original.agents, result.agents)
        assertEquals(original.meta.ignoreRetiming, result.meta.ignoreRetiming)
    }
}
