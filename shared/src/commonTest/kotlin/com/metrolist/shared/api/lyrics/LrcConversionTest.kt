package com.metrolist.shared.api.lyrics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class LrcConversionTest {
    @Test
    fun expandsWholeSecondAndRepeatedTimestampsInTimeOrder() {
        val mlx = assertNotNull(lrcToMlx("[ar:Artist]\n[00:12][00:03.5]Repeat\n[00:04.25]Next\n[01:00.123]Last", null, null))
        val lines = LyricsUtils.parseLyrics(mlx)
        assertEquals(listOf(3500L, 4250L, 12000L, 60123L), lines.map { it.time })
        assertEquals(listOf("Repeat", "Next", "Repeat", "Last"), lines.map { it.text })
    }
}
