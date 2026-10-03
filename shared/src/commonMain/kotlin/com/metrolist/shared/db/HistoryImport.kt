package com.metrolist.shared.db

private const val DAY_MS = 86_400_000L
private val RELATIVE_HISTORY_DATE = Regex("""(\d+|a|an|one) (minute|hour|day|week|month|year)s? ago""")

fun estimateHistoryPlayedAtMs(
    playedText: String,
    index: Int,
    now: Long,
): Long? {
    val lower = playedText.trim().lowercase()
    val age =
        when (lower) {
            "today", "just now" -> {
                0L
            }

            "yesterday" -> {
                DAY_MS
            }

            "last week" -> {
                10 * DAY_MS
            }

            "this week" -> {
                3 * DAY_MS
            }

            "last month" -> {
                45 * DAY_MS
            }

            "this month" -> {
                15 * DAY_MS
            }

            else -> {
                val match = RELATIVE_HISTORY_DATE.matchEntire(lower) ?: return null
                val countText = match.groupValues[1]
                val count = if (countText.first().isDigit()) countText.toLongOrNull() ?: return null else 1L
                val unit =
                    when (match.groupValues[2]) {
                        "minute" -> 60_000L
                        "hour" -> 3_600_000L
                        "day" -> DAY_MS
                        "week" -> 7 * DAY_MS
                        "month" -> 30 * DAY_MS
                        "year" -> 365 * DAY_MS
                        else -> return null
                    }
                if (count > now / unit) return null
                count * unit
            }
        }
    return (now - age - index.coerceAtLeast(0) * 1000L).takeIf { it > 0L }
}
