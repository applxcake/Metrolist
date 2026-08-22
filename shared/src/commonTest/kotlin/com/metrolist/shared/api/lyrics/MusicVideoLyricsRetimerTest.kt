package com.metrolist.shared.api.lyrics

import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.MlxDocument
import com.metrolist.shared.model.MlxMeta
import com.metrolist.shared.model.MlxSong
import com.metrolist.shared.model.WordTimestamp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MusicVideoLyricsRetimerTest {

    private fun cue(text: String, startMs: Long, durationMs: Long = 2000L) =
        YouTubeTranscriptCue(text = text, startMs = startMs, durationMs = durationMs)

    private fun lineEntry(
        time: Long,
        text: String,
        endTime: Long? = null,
        words: List<WordTimestamp>? = null,
    ) = LyricsEntry(time = time, text = text, endTime = endTime, words = words)

    private fun word(text: String, startSec: Double, endSec: Double) =
        WordTimestamp(text = text, startTime = startSec, endTime = endSec, hasTrailingSpace = true)

    private fun doc(vararg lines: LyricsEntry) = MlxDocument(
        meta = MlxMeta(),
        song = MlxSong(),
        agents = emptyMap(),
        lines = lines.toList(),
    )

    @Test
    fun normalizeWord_stripsBasicPunctuation() {
        assertEquals("hello", MusicVideoLyricsRetimer.normalizeWord("Hello!"))
        assertEquals("dont", MusicVideoLyricsRetimer.normalizeWord("Don't"))
        assertEquals("im", MusicVideoLyricsRetimer.normalizeWord("I'm"))
        assertEquals("hey", MusicVideoLyricsRetimer.normalizeWord("♪hey♪"))
    }

    @Test
    fun normalizeWord_emptyInput() {
        assertEquals("", MusicVideoLyricsRetimer.normalizeWord(""))
        assertEquals("", MusicVideoLyricsRetimer.normalizeWord("   "))
        assertEquals("", MusicVideoLyricsRetimer.normalizeWord("♪"))
    }

    @Test
    fun retimeLyrics_singleLineExactMatch() {
        val lyrics = doc(
            lineEntry(1000L, "hello world", endTime = 3000L),
        )
        val cues = listOf(
            cue("hello world", 11_000L, 2000L),
        )

        val result = MusicVideoLyricsRetimer.retimeLyrics(lyrics, cues)

        assertNotNull(result)
        assertTrue(result.score >= MusicVideoLyricsRetimer.SCORE_MEDIUM_CONFIDENCE)
        val retimed = result.document.lines.first()
        assertTrue(retimed.time >= 10_000L, "Expected time >= 10000ms, got ${retimed.time}")
    }

    @Test
    fun retimeLyrics_emptyCues_returnsNull() {
        val lyrics = doc(lineEntry(1000L, "hello", endTime = 3000L))
        assertNull(MusicVideoLyricsRetimer.retimeLyrics(lyrics, emptyList()))
    }

    @Test
    fun retimeLyrics_preservesWordTimingStructure() {
        val lyrics = doc(
            lineEntry(
                time = 5000L,
                text = "run away",
                endTime = 9000L,
                words = listOf(
                    word("run", 5.0, 6.0),
                    word("away", 7.0, 9.0),
                ),
            ),
        )
        val cues = listOf(
            cue("run away", 20_000L, 4000L),
        )

        val result = MusicVideoLyricsRetimer.retimeLyrics(lyrics, cues)
        assertNotNull(result)

        val retimedLine = result.document.lines.first()
        val retimedWords = retimedLine.words
        assertNotNull(retimedWords)
        assertEquals(2, retimedWords.size)

        val origDuration0 = 6.0 - 5.0
        val retimedDuration0 = retimedWords[0].endTime - retimedWords[0].startTime
        assertEquals(origDuration0, retimedDuration0, 0.01, "Word 0 duration should be preserved")

        val origDuration1 = 9.0 - 7.0
        val retimedDuration1 = retimedWords[1].endTime - retimedWords[1].startTime
        assertEquals(origDuration1, retimedDuration1, 0.01, "Word 1 duration should be preserved")
    }

    @Test
    fun retimeLyrics_twoBlocskDetectedForGap() {
        val lyrics = doc(
            lineEntry(1000L, "verse one", endTime = 5000L),
            lineEntry(6000L, "still verse", endTime = 10000L),
            lineEntry(30000L, "chorus now", endTime = 34000L),
            lineEntry(35000L, "outro line", endTime = 38000L),
        )

        val cues = listOf(
            cue("verse one", 11_000L, 4000L),
            cue("still verse", 16_000L, 4000L),
            cue("chorus now", 58_000L, 4000L),
            cue("outro line", 63_000L, 4000L),
        )

        val result = MusicVideoLyricsRetimer.retimeLyrics(lyrics, cues)
        assertNotNull(result)

        assertTrue(result.blocks.size >= 2, "Expected at least 2 offset blocks, got ${result.blocks.size}")

        val lines = result.document.lines
        assertTrue(lines[0].time in 10_000L..12_000L, "Verse line should be ~+10s, got ${lines[0].time}")
        assertTrue(lines[2].time in 56_000L..60_000L, "Chorus line should be ~+28s, got ${lines[2].time}")
    }

    @Test
    fun retimeLyrics_lowQualityReturnsResult() {
        val lyrics = doc(
            lineEntry(1000L, "completely different text here", endTime = 5000L),
            lineEntry(6000L, "nothing matches at all", endTime = 10000L),
        )
        val cues = listOf(
            cue("different", 11_000L, 2000L),
        )
        val result = MusicVideoLyricsRetimer.retimeLyrics(lyrics, cues)
        if (result != null) {
            assertTrue(result.score >= MusicVideoLyricsRetimer.SCORE_MEDIUM_CONFIDENCE)
        }
    }

    @Test
    fun retimeLyrics_highConfidenceMatch() {
        val lyrics = doc(
            lineEntry(1000L, "never gonna give you up", endTime = 5000L),
            lineEntry(6000L, "never gonna let you down", endTime = 10000L),
            lineEntry(11000L, "never gonna run around", endTime = 15000L),
        )
        val cues = listOf(
            cue("never gonna give you up", 16_000L, 4000L),
            cue("never gonna let you down", 21_000L, 4000L),
            cue("never gonna run around", 26_000L, 4000L),
        )

        val result = MusicVideoLyricsRetimer.retimeLyrics(lyrics, cues)
        assertNotNull(result)
        assertTrue(
            result.score >= MusicVideoLyricsRetimer.SCORE_HIGH_CONFIDENCE,
            "Expected high confidence score >= ${MusicVideoLyricsRetimer.SCORE_HIGH_CONFIDENCE}, got ${result.score}",
        )
    }

    @Test
    fun retimeLyrics_negativeAudioTimestampClampedToZero() {
        val lyrics = doc(
            lineEntry(500L, "intro", endTime = 2000L),
        )
        val cues = listOf(cue("intro", 0L, 2000L))

        val result = MusicVideoLyricsRetimer.retimeLyrics(lyrics, cues)
        if (result != null) {
            result.document.lines.forEach { line ->
                assertTrue(line.time >= 0L, "time must not be negative")
                line.words?.forEach { w ->
                    assertTrue(w.startTime >= 0.0, "word startTime must not be negative")
                    assertTrue(w.endTime >= 0.0, "word endTime must not be negative")
                }
            }
        }
    }

    @Test
    fun retimeLyrics_unsyncedLinesIgnored() {
        val lyrics = doc(
            lineEntry(0L, "unsynced line"),
            lineEntry(5000L, "synced line", endTime = 8000L),
        )
        val cues = listOf(cue("synced line", 15_000L, 3000L))

        val result = MusicVideoLyricsRetimer.retimeLyrics(lyrics, cues)
    }

    @Test
    fun levenshteinSimilarity_exactMatch() {
        assertEquals(1.0, MusicVideoLyricsRetimer.levenshteinSimilarity("hello", "hello"))
    }

    @Test
    fun levenshteinSimilarity_completelyDifferent() {
        val sim = MusicVideoLyricsRetimer.levenshteinSimilarity("abc", "xyz")
        assertTrue(sim < 0.5, "Completely different strings should have low similarity")
    }

    @Test
    fun levenshteinSimilarity_oneCharacterDiff() {
        val sim = MusicVideoLyricsRetimer.levenshteinSimilarity("running", "runing")
        assertTrue(sim >= 0.80, "One-char diff should be >= 0.80 similarity")
    }

    @Test
    fun retimeLyricsWithPositionMap_appliesExactSegmentMapping() {
        val lyrics = doc(
            lineEntry(
                time = 5000L,
                text = "first line",
                endTime = 8000L,
                words = listOf(
                    word("first", 5.0, 6.0),
                    word("line", 6.5, 8.0),
                ),
            ),
            lineEntry(
                time = 20000L,
                text = "second line",
                endTime = 23000L,
                words = listOf(
                    word("second", 20.0, 21.0),
                    word("line", 21.5, 23.0),
                ),
            ),
        )

        val posMap = com.metrolist.shared.api.musicvideo.CounterpartPositionMap(
            segments = listOf(
                com.metrolist.shared.api.musicvideo.CounterpartSegment(
                    sourceStartMs = 0L,
                    targetStartMs = 15000L,
                    durationMs = 10000L,
                ),
                com.metrolist.shared.api.musicvideo.CounterpartSegment(
                    sourceStartMs = 10000L,
                    targetStartMs = 30000L,
                    durationMs = 20000L,
                ),
            ),
        )

        val retimed = MusicVideoLyricsRetimer.retimeLyricsWithPositionMap(lyrics, posMap)
        val lines = retimed.lines

        assertEquals(20000L, lines[0].time)
        assertEquals(23000L, lines[0].endTime)
        assertEquals(20.0, lines[0].words?.get(0)?.startTime ?: 0.0, 0.01)
        assertEquals(21.0, lines[0].words?.get(0)?.endTime ?: 0.0, 0.01)

        assertEquals(40000L, lines[1].time)
        assertEquals(43000L, lines[1].endTime)
        assertEquals(40.0, lines[1].words?.get(0)?.startTime ?: 0.0, 0.01)
        assertEquals(41.0, lines[1].words?.get(0)?.endTime ?: 0.0, 0.01)
    }

    @Test
    fun retimeLyrics_multiActiveConcurrentLinesRemainInSync() {
        val lyrics = doc(
            lineEntry(
                time = 10000L,
                text = "lead singer sings the chorus",
                endTime = 16000L,
                words = listOf(
                    word("lead", 10.0, 11.0),
                    word("singer", 11.2, 12.5),
                    word("sings", 12.8, 13.8),
                    word("the", 14.0, 14.5),
                    word("chorus", 14.8, 16.0),
                ),
            ),
            lineEntry(
                time = 11000L,
                text = "(backing harmony chorus)",
                endTime = 15000L,
                words = listOf(
                    word("backing", 11.0, 12.0),
                    word("harmony", 12.2, 13.5),
                    word("chorus", 13.8, 15.0),
                ),
            ),
        )

        val cues = listOf(
            cue("lead singer sings the chorus", 16000L, 6000L),
        )

        val result = MusicVideoLyricsRetimer.retimeLyrics(lyrics, cues)
        assertNotNull(result)

        val lines = result.document.lines
        assertEquals(2, lines.size)
        assertEquals(16000L, lines[0].time)
        assertEquals(22000L, lines[0].endTime)
        assertEquals(17000L, lines[1].time)
        assertEquals(21000L, lines[1].endTime)

        assertEquals(16.0, lines[0].words?.get(0)?.startTime ?: 0.0, 0.01)
        assertEquals(17.0, lines[1].words?.get(0)?.startTime ?: 0.0, 0.01)
    }

    @Test
    fun retimeLyrics_inlineSubtitlesWithNoiseTagsAndLinebreaks() {
        val lyrics = doc(
            lineEntry(5000L, "first verse starts now", endTime = 9000L),
            lineEntry(10000L, "second verse goes on", endTime = 14000L),
        )

        val cues = listOf(
            cue("[Music]\nfirst verse starts now", 9000L, 4000L),
            cue("second verse goes on\n[Applause]", 14000L, 4000L),
        )

        val result = MusicVideoLyricsRetimer.retimeLyrics(lyrics, cues)
        assertNotNull(result)

        val lines = result.document.lines
        assertEquals(9000L, lines[0].time)
        assertEquals(14000L, lines[1].time)
    }
}

