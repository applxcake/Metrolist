package com.metrolist.shared.ui.statistics

import kotlinx.datetime.LocalDate
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StatisticsFormatterTest {
    @Test
    fun chartLabelsAndExactCountsFollowTheSystemLocale() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            val german = StatisticsFormatter()
            assertEquals("12.345", german.number(12345))
            assertEquals("Mo.", german.weekday(LocalDate(2026, 10, 5)))
            assertTrue(german.date(LocalDate(2026, 10, 5)).contains("Oktober"))
            assertEquals("23:00", german.hour(23))
            Locale.setDefault(Locale.forLanguageTag("ar-EG"))
            val arabic = StatisticsFormatter()
            assertEquals("١٢٬٣٤٥", arabic.number(12345))
            assertFalse(arabic.weekday(LocalDate(2026, 10, 5)).contains("Mon"))
            assertTrue(arabic.hour(23).contains("١١"))
        } finally {
            Locale.setDefault(previous)
        }
    }
}
