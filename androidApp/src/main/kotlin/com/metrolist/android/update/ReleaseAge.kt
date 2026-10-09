package com.metrolist.android.update

import android.icu.text.RelativeDateTimeFormatter
import android.icu.text.RelativeDateTimeFormatter.RelativeDateTimeUnit
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

internal fun formatReleaseAge(
    publishedAt: String?,
    now: Instant,
    formatter: RelativeDateTimeFormatter,
): String? {
    val published =
        try {
            Instant.parse(publishedAt ?: return null)
        } catch (_: DateTimeParseException) {
            return null
        }
    if (published > now) return null

    val elapsed = Duration.between(published, now)
    val months = ChronoUnit.MONTHS.between(published.atOffset(ZoneOffset.UTC), now.atOffset(ZoneOffset.UTC))
    val (amount, unit) =
        when {
            months >= 12 -> months / 12 to RelativeDateTimeUnit.YEAR
            months >= 1 -> months to RelativeDateTimeUnit.MONTH
            elapsed.toDays() >= 1 -> elapsed.toDays() to RelativeDateTimeUnit.DAY
            elapsed.toHours() >= 1 -> elapsed.toHours() to RelativeDateTimeUnit.HOUR
            elapsed.toMinutes() >= 1 -> elapsed.toMinutes() to RelativeDateTimeUnit.MINUTE
            else -> return formatter.format(0.0, RelativeDateTimeUnit.SECOND)
        }
    return formatter.formatNumeric(-amount.toDouble(), unit)
}
