package com.metrolist.shared.db

import kotlin.test.Test
import kotlin.test.assertEquals

class HistoryImportTest {
    @Test
    fun relativeHistoryEstimatesRetainDesktopAndAndroidSharedSemantics() {
        val now = 2_000_000_000_000L
        assertEquals(now - 2 * 60_000L - 1000L, estimateHistoryPlayedAtMs("2 minutes ago", 1, now))
        assertEquals(now - 86_400_000L, estimateHistoryPlayedAtMs("yesterday", 0, now))
        assertEquals(now - 10 * 86_400_000L, estimateHistoryPlayedAtMs("last week", 0, now))
        assertEquals(now - 15 * 86_400_000L, estimateHistoryPlayedAtMs("this month", 0, now))
    }
}
