package com.metrolist.shared.ui.statistics

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StatisticsChartDataTest {
    @Test
    fun countScalesRemainBoundedAndDoNotOverflow() {
        for (maximum in listOf(-1, 0, 1, 4, 5, 8, 9, 20, 21, 999, 1000, 1001, Int.MAX_VALUE)) {
            val ticks = listeningCountTicks(maximum)
            assertEquals(0L, ticks.first())
            assertTrue(ticks.last() >= maximum.coerceAtLeast(1))
            assertTrue(ticks.size in 2..5)
            assertEquals(1, ticks.zipWithNext { a, b -> b - a }.distinct().size)
        }
    }

    @Test
    fun bucketsPartitionAllValuesWithZeroSeparateAndNoEmptyRanges() {
        assertEquals(listOf(0..0), listeningCountBuckets(0))
        assertEquals(listOf(0..0, 1..1), listeningCountBuckets(1))
        assertEquals(listOf(0..0, 1..1, 2..2, 3..3), listeningCountBuckets(3))
        assertEquals(listOf(0..0, 1..2, 3..5, 6..7, 8..10), listeningCountBuckets(10))
        for (maximum in listOf(0, 1, 2, 3, 4, 5, 10, 101, Int.MAX_VALUE)) {
            val buckets = listeningCountBuckets(maximum)
            assertEquals(0..0, buckets.first())
            assertEquals(maximum, buckets.last().last)
            assertTrue(buckets.all { !it.isEmpty() })
            assertTrue(buckets.zipWithNext().all { (a, b) -> a.last.toLong() + 1 == b.first.toLong() })
        }
    }

    @Test
    fun calendarAlignsWeekdaysAcrossYearAndLeapDayAndExcludesFutureAndOffscreenCounts() {
        val today = LocalDate(2024, 3, 1)
        val weeks = listeningActivityWeeks(today, mapOf("2024-02-29" to 7, "2024-03-01" to 2, "2024-03-02" to 99, "2020-01-01" to 999))
        assertEquals(15, weeks.size)
        assertTrue(weeks.all { it.size == 7 })
        assertEquals(LocalDate(2023, 11, 20), weeks.first().first()?.date)
        assertEquals(StatisticsDay(LocalDate(2024, 2, 29), 7), weeks.last()[3])
        assertEquals(StatisticsDay(today, 2), weeks.last()[4])
        assertNull(weeks.last()[5])
        assertNull(weeks.last()[6])
        assertEquals(9, weeks.flatten().filterNotNull().sumOf { it.count })
        weeks.forEach { week -> week.forEachIndexed { index, day -> day?.let { assertEquals(index, it.date.dayOfWeek.ordinal) } } }
    }

    @Test
    fun selectedPeriodOmitsUnknownDaysAndKeepsRealZeroDays() {
        val weeks =
            listeningActivityWeeks(
                LocalDate(2024, 3, 1),
                mapOf("2024-02-29" to 7, "2024-02-20" to 99),
                firstDate = LocalDate(2024, 2, 23),
            )
        assertEquals(2, weeks.size)
        assertTrue(weeks.first().take(4).all { it == null })
        val days = weeks.flatten().filterNotNull()
        assertEquals(8, days.size)
        assertEquals(StatisticsDay(LocalDate(2024, 2, 23), 0), days.first())
        assertEquals(7, days.sumOf { it.count })
        assertNull(weeks.last()[5])
    }

    @Test
    fun emptyHistoryAndMondaySundayBoundariesKeepTodaySelectable() {
        val monday = listeningActivityWeeks(LocalDate(2026, 10, 5), emptyMap())
        assertEquals(StatisticsDay(LocalDate(2026, 10, 5), 0), monday.last().first())
        assertEquals(6, monday.last().count { it == null })
        val sunday = listeningActivityWeeks(LocalDate(2026, 10, 11), emptyMap())
        assertEquals(105, sunday.flatten().filterNotNull().size)
        assertTrue(sunday.flatten().filterNotNull().all { it.count == 0 })
    }
}
