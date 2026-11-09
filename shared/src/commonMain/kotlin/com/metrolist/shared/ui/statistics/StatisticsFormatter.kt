package com.metrolist.shared.ui.statistics

import kotlinx.datetime.LocalDate

/** Platform formatters use the selected locale, or the system locale when none is supplied. */
internal expect class StatisticsFormatter(
    languageTag: String? = null,
) {
    fun number(value: Long): String

    fun date(value: LocalDate): String

    fun weekday(value: LocalDate): String

    fun month(value: LocalDate): String

    fun hour(value: Int): String
}
