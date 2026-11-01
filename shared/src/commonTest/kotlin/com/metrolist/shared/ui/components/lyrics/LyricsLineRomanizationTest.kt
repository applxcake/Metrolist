package com.metrolist.shared.ui.components.lyrics

import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.WordTimestamp
import com.metrolist.shared.ui.components.lyrics.words.romanizedSyllableText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LyricsLineRomanizationTest {
    @Test
    fun lineOnlyRomanizationHasNoSyllableTiming() {
        val word = WordTimestamp("変", 56.319, 56.504, hasTrailingSpace = false)
        val entry =
            LyricsEntry(
                time = 56_319,
                text = "変わらないはずのものが",
                words = listOf(word),
                romanizedText = "kawaranaihazunomonoga",
            )

        assertFalse(entry.hasTimedRomanization())
        assertTrue(entry.copy(romanizedWords = listOf(word.copy(text = "ka"))).hasTimedRomanization())
    }

    @Test
    fun koreanRomanizationPreservesOneTtieosseugiWhenSpacingSourcesOverlap() {
        val word = WordTimestamp("녕 ", 0.0, 1.0, hasTrailingSpace = true)

        assertEquals("녕 ", romanizedSyllableText(word, hasMainTrailingSpace = false))
        assertEquals("녕 ", romanizedSyllableText(word, hasMainTrailingSpace = true))
        assertEquals("녕 ", romanizedSyllableText(word.copy(text = "녕\u00A0", hasTrailingSpace = false)))
        assertEquals("녕 ", romanizedSyllableText(word.copy(text = "녕", hasTrailingSpace = false), hasMainTrailingSpace = true))
        assertEquals("녕", romanizedSyllableText(word.copy(text = "녕", hasTrailingSpace = false)))
    }
}
