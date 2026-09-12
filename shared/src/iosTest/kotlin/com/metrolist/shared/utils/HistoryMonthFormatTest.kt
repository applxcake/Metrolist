package com.metrolist.shared.utils

import platform.Foundation.NSLocale
import platform.Foundation.currentLocale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class HistoryMonthFormatTest {
    @Test
    fun monthNamesAndFieldOrderFollowTheLocale() {
        val playedAt = Instant.parse("2026-09-15T12:00:00Z").toEpochMilliseconds()
        assertEquals("settembre 2026", formatHistoryMonth(playedAt, NSLocale("it_IT")))
        assertEquals("2026年9月", formatHistoryMonth(playedAt, NSLocale("ja_JP")))
        assertEquals(formatHistoryMonth(playedAt, NSLocale.currentLocale), formatHistoryMonth(playedAt))
    }
}
