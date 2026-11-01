package com.metrolist.shared.utils

import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class HistoryMonthFormatTest {
    @Test
    fun monthAndYearFollowLocaleOrder() {
        val playedAt =
            LocalDate
                .of(2026, 9, 15)
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        assertEquals("2026年9月", formatHistoryMonth(playedAt, Locale.JAPAN))
        assertEquals("settembre 2026", formatHistoryMonth(playedAt, Locale.ITALY))
    }
}
