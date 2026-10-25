package com.metrolist.shared.model

import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

/** Listening window of the "My top" playlist. The order here is the order of the sort menu. */
enum class TopPlaylistPeriod(
    private val windowMillis: Long?,
) {
    ALL_TIME(null),
    PAST_24_HOURS(24.hours.inWholeMilliseconds),
    PAST_WEEK(7.days.inWholeMilliseconds),
    PAST_MONTH(30.days.inWholeMilliseconds),
    PAST_YEAR(365.days.inWholeMilliseconds),
    ;

    /** Start of the window, in epoch milliseconds, for [nowMillis]; 0 for the whole listening history. */
    fun fromTimestamp(nowMillis: Long): Long = windowMillis?.let { (nowMillis - it).coerceAtLeast(0L) } ?: 0L
}

/** The database returns the most listened songs first; [SortDirection.ASCENDING] shows the least listened first. */
fun List<SongItem>.sortedForTopPlaylist(direction: SortDirection): List<SongItem> =
    if (direction == SortDirection.DESCENDING) this else asReversed()
