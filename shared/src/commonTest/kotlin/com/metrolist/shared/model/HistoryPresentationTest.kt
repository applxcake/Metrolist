package com.metrolist.shared.model

import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class HistoryPresentationTest {
    @Test
    fun groupingFormatsEachLocalMonthOnce() {
        val dates = listOf("2026-07-01T00:00:00Z", "2026-07-02T00:00:00Z", "2025-07-01T00:00:00Z")
        val entries =
            dates.mapIndexed { index, date ->
                HistoryEntryUi(index.toString(), "song", "Title", "Artist", null, null, Instant.parse(date).toEpochMilliseconds(), null)
            }
        var calls = 0
        val groups =
            groupHistory(entries, now, emptyMap(), {
                calls++
                it.toString()
            }, utc)
        assertEquals(2, calls)
        assertEquals(listOf(2, 1), groups.values.map { it.size })
        calls = 0
        groupHistory(entries, now, emptyMap(), {
            calls++
            it.toString()
        }, TimeZone.of("America/Los_Angeles"))
        assertEquals(3, calls)
    }

    private val utc = TimeZone.UTC
    private val now = Instant.parse("2026-08-20T12:00:00Z").toEpochMilliseconds()

    @Test
    fun groupsRelativeDatesAtTheirBoundaries() {
        assertEquals(HistoryDateBucket.TODAY, bucket("2026-08-20T00:00:00Z"))
        assertEquals(HistoryDateBucket.YESTERDAY, bucket("2026-08-19T12:00:00Z"))
        assertEquals(HistoryDateBucket.THIS_WEEK, bucket("2026-08-14T12:00:00Z"))
        assertEquals(HistoryDateBucket.LAST_WEEK, bucket("2026-08-13T12:00:00Z"))
        assertEquals(HistoryDateBucket.MONTH, bucket("2026-08-06T12:00:00Z"))
    }

    @Test
    fun formatsTimeTextBasedOnSortMode() {
        val entry =
            HistoryEntryUi(
                id = "1",
                songId = "song-1",
                title = "Song",
                artists = "Artist",
                album = null,
                thumbnailUrl = null,
                playedAt = now,
                remoteFeedbackToken = null,
                playTimeMs = 123_000L,
            )

        assertEquals("2:03", historyEntryTimeText(entry, HistorySortMode.PLAY_TIME) { "5 minutes ago" })
        assertEquals("5 minutes ago", historyEntryTimeText(entry, HistorySortMode.NEWEST) { "5 minutes ago" })
        assertEquals("5 minutes ago", historyEntryTimeText(entry, HistorySortMode.TITLE) { "5 minutes ago" })
    }

    @Test
    fun selectingAndDeselectingDisplayedHistoryPreservesHiddenSelections() {
        val selected = setOf("hidden", "first")
        val displayed = setOf("first", "second")
        val all = toggleDisplayedHistorySelection(selected, displayed)
        assertEquals(setOf("hidden", "first", "second"), all)
        assertEquals(setOf("hidden"), toggleDisplayedHistorySelection(all, displayed))
        assertEquals(emptySet<String>(), toggleDisplayedHistorySelection(emptySet(), emptySet()))
    }

    private fun bucket(timestamp: String) = historyDateBucket(Instant.parse(timestamp).toEpochMilliseconds(), now, utc)
}
