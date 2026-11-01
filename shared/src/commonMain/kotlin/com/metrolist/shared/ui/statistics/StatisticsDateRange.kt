package com.metrolist.shared.ui.statistics

import com.metrolist.shared.ui.screens.StatisticsPeriod
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.serialization.Serializable
import kotlin.time.Clock

@Serializable
data class StatisticsDateRange(
    val start: LocalDate,
    val end: LocalDate,
) {
    init {
        require(start <= end)
    }

    // History queries include both bounds; the next local midnight handles DST correctly.
    fun epochRange(zone: TimeZone = TimeZone.currentSystemDefault()): Pair<Long, Long> =
        start.atStartOfDayIn(zone).toEpochMilliseconds() to
            (end.plus(1, DateTimeUnit.DAY).atStartOfDayIn(zone).toEpochMilliseconds() - 1)
}

internal enum class StatisticsCalendarPeriod {
    MONDAY_WEEK,
    FRIDAY_WEEK,
    MONTH,
    YEAR,
    ;

    fun containing(date: LocalDate): StatisticsDateRange {
        val start =
            when (this) {
                MONDAY_WEEK -> date.minus(date.dayOfWeek.ordinal, DateTimeUnit.DAY)
                FRIDAY_WEEK -> date.minus((date.dayOfWeek.ordinal + 3) % 7, DateTimeUnit.DAY)
                MONTH -> LocalDate(date.year, date.month, 1)
                YEAR -> LocalDate(date.year, 1, 1)
            }
        val unit =
            when (this) {
                MONDAY_WEEK, FRIDAY_WEEK -> DateTimeUnit.WEEK
                MONTH -> DateTimeUnit.MONTH
                YEAR -> DateTimeUnit.YEAR
            }
        return StatisticsDateRange(start, start.plus(1, unit).minus(1, DateTimeUnit.DAY))
    }
}

fun StatisticsPeriod.epochRange(
    dateRange: StatisticsDateRange? = null,
    clock: Clock = Clock.System,
    zone: TimeZone = TimeZone.currentSystemDefault(),
): Pair<Long, Long> {
    if (dateRange != null) return dateRange.epochRange(zone)
    val now = clock.now()
    val start =
        when (this) {
            StatisticsPeriod.WEEK -> now.minus(1, DateTimeUnit.WEEK, zone)
            StatisticsPeriod.MONTH -> now.minus(1, DateTimeUnit.MONTH, zone)
            StatisticsPeriod.THREE_MONTHS -> now.minus(3, DateTimeUnit.MONTH, zone)
            StatisticsPeriod.SIX_MONTHS -> now.minus(6, DateTimeUnit.MONTH, zone)
            StatisticsPeriod.YEAR -> now.minus(1, DateTimeUnit.YEAR, zone)
            StatisticsPeriod.ALL -> null
        }
    return (start?.toEpochMilliseconds() ?: 0L) to now.toEpochMilliseconds()
}
