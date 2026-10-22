package com.metrolist.shared.ui.components.lyrics.words

import com.metrolist.shared.model.WordTimestamp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LyricsShapingTest {
    @Test
    fun wordEmphasisRequiresTheActiveLineEvenWithOverlappingTimestampsOrRetainedAnimation() {
        val midWord = 0.45f
        assertEquals(midWord, wordEmphasisFraction(true, 15_000L, 14_000L, midWord))
        assertEquals(0f, wordEmphasisFraction(false, 15_000L, 14_000L, midWord))
        assertEquals(0f, wordEmphasisFraction(false, 15_000L, 18_000L, midWord))
        assertEquals(0f, wordEmphasisFraction(true, 12_000L, 14_000L, midWord))
        assertEquals(0f, wordEmphasisFraction(false, 12_000L, 14_000L, midWord))
    }

    @Test
    fun devanagariConjunctAndVowelSignsKeepTheirShapingContextAndTiming() {
        val words =
            listOf(
                WordTimestamp("स्", 0.0, 0.2, false),
                WordTimestamp("कू", 0.2, 0.5, false),
                WordTimestamp("ल", 0.5, 1.0, true),
                WordTimestamp("में", 1.1, 1.5),
            )
        val ranges = shapingWordRanges(words)
        val merged = mergeShapingWords(words, ranges)
        assertEquals(listOf("स्कूल", "में"), merged.map { it.text })
        assertEquals(0.0, merged.first().startTime)
        assertEquals(1.0, merged.first().endTime)
        assertTrue(merged.first().hasTrailingSpace)
        val romanized = words.zip(listOf("s", "koo", "l", "mein")) { word, text -> word.copy(text = text) }
        assertEquals(listOf("skool", "mein"), mergeShapingWords(romanized, ranges).map { it.text })
    }

    @Test
    fun shapingProtectsCombiningAndJoiningScriptsWithoutMergingLatinOrCjkSyllables() {
        for (text in listOf("छोटे", "कि", "क्ष", "தமிழ்", "বাংলা", "عربي", "e\u0301", "👩‍💻")) {
            assertTrue(isJoiningScript(text), text)
        }
        for (text in listOf("hello", "日本語", "한글")) assertFalse(isJoiningScript(text), text)
        val words = listOf(WordTimestamp("hel", 0.0, 0.5, false), WordTimestamp("lo", 0.5, 1.0))
        assertEquals(words, mergeShapingWords(words, shapingWordRanges(words)))
    }
}
