package com.metrolist.shared.ui.statistics

import com.metrolist.shared.ui.navigation.Screen
import com.metrolist.shared.ui.screens.StatisticsPeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Clock
import kotlin.time.Instant

class StatisticsDateRangeTest {
    @Test
    fun inclusiveDatesFollowLocalMidnightsAcrossBothDstTransitions() {
        val zone = TimeZone.of("Europe/Warsaw")
        for ((date, start, end, hours) in listOf(
            listOf("2026-03-29", "2026-03-28T23:00:00Z", "2026-03-29T22:00:00Z", "23"),
            listOf("2026-10-25", "2026-10-24T22:00:00Z", "2026-10-25T23:00:00Z", "25"),
        )) {
            val day = LocalDate.parse(date)
            val range = StatisticsDateRange(day, day).epochRange(zone)
            assertEquals(Instant.parse(start).toEpochMilliseconds(), range.first)
            assertEquals(Instant.parse(end).toEpochMilliseconds() - 1, range.second)
            assertEquals(hours.toLong() * 3_600_000, range.second - range.first + 1)
        }
        assertFailsWith<IllegalArgumentException> { StatisticsDateRange(LocalDate(2026, 2, 2), LocalDate(2026, 2, 1)) }
    }

    @Test
    fun calendarWeeksUseBothRequestedBoundariesAcrossYears() {
        val mondayWeek = StatisticsDateRange(LocalDate(2025, 12, 29), LocalDate(2026, 1, 4))
        val fridayWeek = StatisticsDateRange(LocalDate(2025, 12, 26), LocalDate(2026, 1, 1))
        assertEquals(mondayWeek, StatisticsCalendarPeriod.MONDAY_WEEK.containing(LocalDate(2026, 1, 1)))
        assertEquals(mondayWeek, StatisticsCalendarPeriod.MONDAY_WEEK.containing(mondayWeek.start))
        assertEquals(mondayWeek, StatisticsCalendarPeriod.MONDAY_WEEK.containing(mondayWeek.end))
        assertEquals(fridayWeek, StatisticsCalendarPeriod.FRIDAY_WEEK.containing(LocalDate(2026, 1, 1)))
        assertEquals(fridayWeek, StatisticsCalendarPeriod.FRIDAY_WEEK.containing(fridayWeek.start))
        assertEquals(
            StatisticsDateRange(LocalDate(2026, 1, 2), LocalDate(2026, 1, 8)),
            StatisticsCalendarPeriod.FRIDAY_WEEK.containing(LocalDate(2026, 1, 2)),
        )
    }

    @Test
    fun calendarMonthsAndYearsIncludeLeapDaysAndTheFinalDay() {
        assertEquals(
            StatisticsDateRange(LocalDate(2024, 2, 1), LocalDate(2024, 2, 29)),
            StatisticsCalendarPeriod.MONTH.containing(LocalDate(2024, 2, 15)),
        )
        assertEquals(
            StatisticsDateRange(LocalDate(2025, 2, 1), LocalDate(2025, 2, 28)),
            StatisticsCalendarPeriod.MONTH.containing(LocalDate(2025, 2, 28)),
        )
        assertEquals(
            StatisticsDateRange(LocalDate(2024, 1, 1), LocalDate(2024, 12, 31)),
            StatisticsCalendarPeriod.YEAR.containing(LocalDate(2024, 2, 29)),
        )
    }

    @Test
    fun explicitDatesOverrideRollingPresetsAndSurviveDetailNavigationSerialization() {
        val clock =
            object : Clock {
                override fun now(): Instant = Instant.parse("2026-03-31T12:00:00Z")
            }
        val dates = StatisticsDateRange(LocalDate(2024, 2, 1), LocalDate(2024, 2, 29))
        assertEquals(dates.epochRange(TimeZone.UTC), StatisticsPeriod.WEEK.epochRange(dates, clock, TimeZone.UTC))
        assertEquals(
            Instant.parse("2026-02-28T12:00:00Z").toEpochMilliseconds() to clock.now().toEpochMilliseconds(),
            StatisticsPeriod.MONTH.epochRange(clock = clock, zone = TimeZone.UTC),
        )
        assertEquals(0L to clock.now().toEpochMilliseconds(), StatisticsPeriod.ALL.epochRange(clock = clock, zone = TimeZone.UTC))
        val route = Screen.StatisticsDetail("TRACKS", "WEEK", dates)
        assertEquals(route, Json.decodeFromString<Screen.StatisticsDetail>(Json.encodeToString(route)))
    }

    @Test
    fun historicalChartShowsTheWholeSelectedYearIncludingEmptyDays() {
        val weeks =
            listeningActivityWeeks(
                LocalDate(2024, 12, 31),
                mapOf("2024-01-01" to 1, "2024-12-31" to 2, "2025-01-01" to 99),
                LocalDate(2024, 1, 1),
                showFullRange = true,
            )
        val days = weeks.flatten().filterNotNull()
        assertEquals(366, days.size)
        assertEquals(StatisticsDay(LocalDate(2024, 1, 1), 1), days.first())
        assertEquals(StatisticsDay(LocalDate(2024, 12, 31), 2), days.last())
        assertEquals(3, days.sumOf { it.count })
    }
}
