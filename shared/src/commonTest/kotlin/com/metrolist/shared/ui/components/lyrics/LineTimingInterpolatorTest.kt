package com.metrolist.shared.ui.components.lyrics

import com.metrolist.shared.model.LyricsEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class LineTimingInterpolatorTest {
    @Test
    fun interpolatesWordsAndCjkWithoutChangingExistingTiming() {
        val existing = LyricsEntry(time = 0, text = "intro")
        val entries =
            listOf(
                existing,
                LyricsEntry(time = 1_000, text = "hello world", endTime = 3_000),
                LyricsEntry(time = 3_000, text = "世界", endTime = 4_000),
            )

        val result = interpolateLineTiming(entries)

        assertEquals(listOf("intro"), result[0].words?.map { it.text })
        assertEquals(listOf("hello", "world"), result[1].words?.map { it.text })
        assertEquals(listOf(true, false), result[1].words?.map { it.hasTrailingSpace })
        assertEquals(1.0, result[1].words?.first()?.startTime)
        assertEquals(3.0, result[1].words?.last()?.endTime)
        assertEquals(listOf("世", "界"), result[2].words?.map { it.text })

        val alreadySynced = result[1]
        assertSame(alreadySynced, interpolateLineTiming(listOf(alreadySynced))[0])
        val unsynced = LyricsEntry(time = 0, text = "plain")
        assertSame(unsynced, interpolateLineTiming(listOf(unsynced))[0])
    }
}
