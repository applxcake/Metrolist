package com.metrolist.shared.db

private const val DAY_MS = 86_400_000L

fun estimateHistoryPlayedAtMs(
    playedText: String,
    index: Int,
    now: Long,
): Long {
    val lower = playedText.lowercase()
    val count = Regex("""\d+""").find(lower)?.value?.toLongOrNull() ?: 1L
    val base =
        when {
            "minute" in lower -> now - count * 60_000L
            "hour" in lower -> now - count * 3_600_000L
            "day" in lower && "today" !in lower -> now - count * DAY_MS
            "week" in lower && "this week" !in lower && "last week" !in lower -> now - count * 7 * DAY_MS
            "month" in lower && "this month" !in lower && "last month" !in lower -> now - count * 30 * DAY_MS
            "year" in lower -> now - count * 365 * DAY_MS
            "yesterday" in lower -> now - DAY_MS
            "last week" in lower -> now - 10 * DAY_MS
            "this week" in lower -> now - 3 * DAY_MS
            "last month" in lower -> now - 45 * DAY_MS
            "this month" in lower -> now - 15 * DAY_MS
            else -> now
        }
    return base - index * 1000L
}
