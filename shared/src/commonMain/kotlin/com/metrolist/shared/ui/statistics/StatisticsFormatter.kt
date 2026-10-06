package com.metrolist.shared.ui.statistics

import kotlinx.datetime.LocalDate

/** Platform formatters use the system locale for calendar labels and exact counts. */
internal expect class StatisticsFormatter() {
    fun number(value: Long): String

    fun date(value: LocalDate): String

    fun weekday(value: LocalDate): String

    fun month(value: LocalDate): String

    fun hour(value: Int): String
}
