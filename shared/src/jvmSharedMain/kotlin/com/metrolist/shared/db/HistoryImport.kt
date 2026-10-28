package com.metrolist.shared.db

import com.metrolist.shared.state.GlobalInnerTube
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatterBuilder
import java.util.Locale

private const val DAY_MS = 86_400_000L

internal enum class HistoryDateUnit(
    val durationMs: Long,
) {
    SECOND(1_000L),
    MINUTE(60_000L),
    HOUR(3_600_000L),
    DAY(DAY_MS),
    WEEK(7 * DAY_MS),
    MONTH(30 * DAY_MS),
    YEAR(365 * DAY_MS),
}

internal expect fun historyYearMonthPattern(locale: Locale): String

internal expect fun historyRelativeDateFormatter(locale: Locale): (Double, HistoryDateUnit, Boolean) -> String

fun estimateHistoryPlayedAtMs(
    playedText: String,
    index: Int,
    now: Long,
    locale: Locale = Locale.forLanguageTag(GlobalInnerTube.instance.locale.hl),
    zone: ZoneId = ZoneId.systemDefault(),
): Long? {
    fun normalize(text: String) =
        text
            .trim()
            .lowercase(locale)
            .replace('\u00a0', ' ')
            .replace('\u202f', ' ')
    val text = normalize(playedText)
    if (text.isEmpty()) return null
    val format = historyRelativeDateFormatter(locale)
    val headings =
        listOf(
            Triple(0.0, HistoryDateUnit.SECOND, 0L),
            Triple(0.0, HistoryDateUnit.DAY, 0L),
            Triple(-1.0, HistoryDateUnit.DAY, DAY_MS),
            Triple(-2.0, HistoryDateUnit.DAY, 2 * DAY_MS),
            Triple(0.0, HistoryDateUnit.WEEK, 3 * DAY_MS),
            Triple(-1.0, HistoryDateUnit.WEEK, 10 * DAY_MS),
            Triple(0.0, HistoryDateUnit.MONTH, 15 * DAY_MS),
            Triple(-1.0, HistoryDateUnit.MONTH, 45 * DAY_MS),
        )
    val headingAge = headings.firstOrNull { (amount, unit, _) -> normalize(format(amount, unit, false)) == text }?.third
    val age =
        headingAge ?: run {
            val count =
                Regex("""\p{N}+""")
                    .find(text)
                    ?.value
                    ?.map { it.digitToIntOrNull() ?: return null }
                    ?.joinToString("")
                    ?.toLongOrNull()
            HistoryDateUnit.entries
                .firstOrNull { unit ->
                    count != null && count > 0 && count <= now / unit.durationMs &&
                        normalize(format(-count.toDouble(), unit, true)) == text
                }?.let { checkNotNull(count) * it.durationMs }
        }
    val timestamp =
        if (age != null) {
            now - age
        } else {
            sequenceOf(historyYearMonthPattern(locale), "MMMM uuuu", "LLLL uuuu")
                .mapNotNull { pattern ->
                    runCatching {
                        val parser = DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(pattern).toFormatter(locale)
                        YearMonth
                            .parse(text, parser)
                            .atDay(1)
                            .atStartOfDay(zone)
                            .toInstant()
                            .toEpochMilli()
                    }.getOrNull()
                }.firstOrNull() ?: return null
        }
    return (timestamp - index.coerceAtLeast(0) * 1000L).takeIf { it in 1..now }
}
