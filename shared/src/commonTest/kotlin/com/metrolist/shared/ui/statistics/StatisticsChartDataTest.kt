package com.metrolist.shared.ui.statistics

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StatisticsChartDataTest {
    @Test
    fun sparseBarsStayVisibleWithoutPromotingZeroOrChangingLargerProportions() {
        assertEquals(0f, listeningBarFraction(0, 150, 0.03f))
        assertEquals(0f, listeningBarFraction(-1, 150, 0.03f))
        assertEquals(0.03f, listeningBarFraction(1, 150, 0.03f))
        assertEquals(0.5f, listeningBarFraction(75, 150, 0.03f))
        assertEquals(1f, listeningBarFraction(150, 150, 0.03f))
        assertEquals(1f, listeningBarFraction(Int.MAX_VALUE, 150, 0.03f))
        val fractions = (0..150).map { listeningBarFraction(it, 150, 0.03f) }
        assertTrue(fractions.zipWithNext().all { (a, b) -> a <= b })
    }

    @Test
    fun countScaleRoundsUpToReadableIntegerSteps() {
        assertEquals(listOf(0L, 1L), listeningCountTicks(0))
        assertEquals(listOf(0L, 1L), listeningCountTicks(1))
        assertEquals(listOf(0L, 1L, 2L, 3L), listeningCountTicks(3))
        assertEquals(listOf(0L, 2L, 4L, 6L, 8L), listeningCountTicks(7))
        assertEquals(listOf(0L, 50L, 100L, 150L), listeningCountTicks(137))
        assertEquals(listOf(0L, 500L, 1000L, 1500L, 2000L), listeningCountTicks(1801))
    }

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
    fun emptyHistoryAndMondaySundayBoundariesKeepTodaySelectable() {
        val monday = listeningActivityWeeks(LocalDate(2026, 10, 5), emptyMap())
        assertEquals(StatisticsDay(LocalDate(2026, 10, 5), 0), monday.last().first())
        assertEquals(6, monday.last().count { it == null })
        val sunday = listeningActivityWeeks(LocalDate(2026, 10, 11), emptyMap())
        assertEquals(105, sunday.flatten().filterNotNull().size)
        assertTrue(sunday.flatten().filterNotNull().all { it.count == 0 })
    }
}
