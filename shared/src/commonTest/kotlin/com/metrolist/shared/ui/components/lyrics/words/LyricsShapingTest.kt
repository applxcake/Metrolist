package com.metrolist.shared.ui.components.lyrics.words

import com.metrolist.shared.model.WordTimestamp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LyricsShapingTest {
    @Test
    fun devanagariConjunctAndVowelSignsKeepTheirShapingContextAndTiming() {
        val words =
            listOf(
                WordTimestamp("स्", 0.0, 0.2, false),
                WordTimestamp("कू", 0.2, 0.5, false),
                WordTimestamp("ल", 0.5, 1.0, true),
                WordTimestamp("में", 1.1, 1.5),
            )
        val text = "स्कूल में"
        val aligned = alignSyllablesForFormatting(words, text)
        val reconstructed = reconstructWords(aligned, text)

        assertEquals(listOf("स्कूल", "में"), reconstructed.map { text.substring(it.startIndex, it.endIndex) })
        assertEquals(0L, reconstructed.first().wordStartTimeMs)
        assertEquals(1_000L, reconstructed.first().wordEndTimeMs)
        assertEquals(1_100L, reconstructed.last().wordStartTimeMs)
        assertEquals(1_500L, reconstructed.last().wordEndTimeMs)
        assertEquals(words.take(3), reconstructed.first().syllables.map { it.syllable })
        assertEquals(listOf(words.last()), reconstructed.last().syllables.map { it.syllable })
    }

    @Test
    fun shapingRecognizesCombiningAndJoiningScripts() {
        for (text in listOf("छोटे", "कि", "क्ष", "தமிழ்", "বাংলা", "عربي", "e\u0301", "👩‍💻")) {
            assertTrue(isJoiningScript(text), text)
        }
        for (text in listOf("hello", "日本語", "한글")) assertFalse(isJoiningScript(text), text)
    }

    @Test
    fun reconstructionGroupsLatinAndCjkWordsWhilePreservingSyllableTiming() {
        for (syllables in listOf(listOf("hel", "lo"), listOf("日", "本語"))) {
            val words = listOf(WordTimestamp(syllables[0], 0.0, 0.5, false), WordTimestamp(syllables[1], 0.5, 1.0))
            val text = syllables.joinToString("")
            val aligned = alignSyllablesForFormatting(words, text)
            val reconstructed = reconstructWords(aligned, text).single()

            assertEquals(0, reconstructed.startIndex)
            assertEquals(text.length, reconstructed.endIndex)
            assertEquals(text.length, reconstructed.wordLen)
            assertEquals(0L, reconstructed.wordStartTimeMs)
            assertEquals(1_000L, reconstructed.wordEndTimeMs)
            assertEquals(aligned, reconstructed.syllables)
        }
    }

    @Test
    fun reconstructionSeparatesWordsAtExplicitAndFormattedWhitespace() {
        val cases =
            listOf(
                Triple(WordTimestamp("one", 0.0, 0.5, true), WordTimestamp("two", 0.5, 1.0), "onetwo"),
                Triple(WordTimestamp("one ", 0.0, 0.5, false), WordTimestamp("two", 0.5, 1.0), "one two"),
                Triple(WordTimestamp("one", 0.0, 0.5, false), WordTimestamp(" two", 0.5, 1.0), "one two"),
                Triple(WordTimestamp("one", 0.0, 0.5, false), WordTimestamp("two", 0.5, 1.0), "one\ntwo"),
            )
        for ((first, second, text) in cases) {
            val aligned =
                listOf(AlignedSyllable(first, 0, first.text.length), AlignedSyllable(second, text.length - second.text.length, text.length))
            val reconstructed = reconstructWords(aligned, text)

            assertEquals(2, reconstructed.size, text)
            assertEquals(listOf(first), reconstructed.first().syllables.map { it.syllable })
            assertEquals(listOf(second), reconstructed.last().syllables.map { it.syllable })
        }
    }
}
