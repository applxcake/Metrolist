package com.metrolist.shared.api.lyrics

import com.metrolist.shared.model.MlxWord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class MlxGapSyllableDurationTest {
    @Test
    fun testGapSyllableDurationIsPreserved() {
        val builder = MlxBuilder()
            .meta(source = "Test")
            .song(title = "Test Song")
        
        val words = listOf(
            MlxWord("word1", 1000L, 1500L, true),
            MlxWord("word2", 2000L, 2500L, false)
        )
        
        builder.line(startMs = 1000L, endMs = 3000L, agentId = null, words = words)
        val mlxText = builder.build()
        
        // Assert the generated MLX has start and end markers for all syllables/words
        val expectedLine = "[00:01.000~00:03.000]<00:01.000>word1 <00:01.500><00:02.000>word2<00:02.500>"
        assertTrue(mlxText.contains(expectedLine), "MLX text does not contain expected markers:\n$mlxText")
        
        val parsed = LyricsUtils.parseLyrics(mlxText)
        assertEquals(1, parsed.size)
        val line = parsed.first()
        val parsedWords = assertNotNull(line.words)
        assertEquals(2, parsedWords.size)
        
        val w1 = parsedWords[0]
        assertEquals("word1", w1.text)
        assertEquals(1.0, w1.startTime)
        assertEquals(1.5, w1.endTime)
        
        val w2 = parsedWords[1]
        assertEquals("word2", w2.text)
        assertEquals(2.0, w2.startTime)
        assertEquals(2.5, w2.endTime)
    }
}
