package com.metrolist.shared.model

import kotlin.test.Test
import kotlin.test.assertEquals

class HistorySortTest {
    private data class TestEntry(
        val id: Long,
        val title: String,
        val artists: String,
        val album: String?,
        val playedAt: Long,
        val playTimeMs: Long = 0,
    )

    @Test
    fun equalDatesUseRemoteOrderForBothDirections() {
        val entries = listOf(-2, 0, -1)
        for (mode in listOf(HistorySortMode.NEWEST, HistorySortMode.OLDEST)) {
            for (direction in SortDirection.entries) {
                val sorted =
                    entries.filterAndSortHistory(
                        "",
                        mode,
                        { "Song" },
                        { "Artist" },
                        { null },
                        { 1000 },
                        { null },
                        direction = direction,
                        extractRemoteOrder = { it },
                    )
                assertEquals(if (direction == SortDirection.ASCENDING) listOf(-2, -1, 0) else listOf(0, -1, -2), sorted)
            }
        }
    }

    @Test
    fun filtersAndSortsStably() {
        val entries =
            listOf(
                TestEntry(1, "Beta", "Artist Two", "Album", playedAt = 20, playTimeMs = 5),
                TestEntry(2, "Alpha", "Artist One", null, playedAt = 10, playTimeMs = 50),
            )

        assertEquals(
            listOf(2L),
            entries
                .filterAndSortHistory(
                    "artist one",
                    HistorySortMode.NEWEST,
                    extractTitle = { it.title },
                    extractArtists = { it.artists },
                    extractAlbum = { it.album },
                    extractPlayedAt = { it.playedAt },
                    extractPlayTimeMs = { it.playTimeMs },
                ).map { it.id },
        )
        assertEquals(
            listOf(2L, 1L),
            entries
                .filterAndSortHistory(
                    "",
                    HistorySortMode.TITLE,
                    extractTitle = { it.title },
                    extractArtists = { it.artists },
                    extractAlbum = { it.album },
                    extractPlayedAt = { it.playedAt },
                    extractPlayTimeMs = { it.playTimeMs },
                ).map { it.id },
        )
        assertEquals(
            listOf(2L, 1L),
            entries
                .filterAndSortHistory(
                    "",
                    HistorySortMode.PLAY_TIME,
                    extractTitle = { it.title },
                    extractArtists = { it.artists },
                    extractAlbum = { it.album },
                    extractPlayedAt = { it.playedAt },
                    extractPlayTimeMs = { it.playTimeMs },
                ).map { it.id },
        )
    }

    @Test
    fun directionAppliesToAllHistorySortsWithSearch() {
        val entries =
            listOf(
                TestEntry(1, "Alpha", "Artist A", null, 10, 100),
                TestEntry(2, "Beta", "Artist B", null, 20, 200),
                TestEntry(3, "Excluded", "Other", null, 30, 300),
            )
        for (sort in HistorySortMode.entries) {
            fun sorted(direction: SortDirection) =
                entries
                    .filterAndSortHistory(
                        "artist",
                        sort,
                        TestEntry::title,
                        TestEntry::artists,
                        TestEntry::album,
                        TestEntry::playedAt,
                        TestEntry::playTimeMs,
                        direction = direction,
                    ).map { it.id }
            assertEquals(listOf(1L, 2L), sorted(SortDirection.ASCENDING))
            assertEquals(listOf(2L, 1L), sorted(SortDirection.DESCENDING))
        }
    }

    @Test
    fun albumFilterMatch() {
        val entries =
            listOf(
                TestEntry(1, "Song", "Artist", "My Album", playedAt = 1),
                TestEntry(2, "Other", "Artist", null, playedAt = 2),
            )

        assertEquals(
            listOf(1L),
            entries
                .filterAndSortHistory(
                    "album",
                    HistorySortMode.NEWEST,
                    extractTitle = { it.title },
                    extractArtists = { it.artists },
                    extractAlbum = { it.album },
                    extractPlayedAt = { it.playedAt },
                    extractPlayTimeMs = { null },
                ).map { it.id },
        )
    }
}
