package com.metrolist.shared.db

import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class HistoryVisibilityTest {
    @Test
    fun blocksSnapshotArtistNamesAndSongIdsWithoutLosingUnknownListeningTime() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
        try {
            val rows =
                listOf(
                    StoredHistoryRow(1, "first", "One", "Artist One", null, null, null, 1, "LOCAL", null, null),
                    StoredHistoryRow(2, "second", "Two", "Artist Two", null, 300, null, 1, "YOUTUBE", null, null),
                    StoredHistoryRow(3, "third", "Three", "Artist Two", null, null, null, 1, "LOCAL", null, 25_000),
                    StoredHistoryRow(4, "fourth", "Four", "Museum of Love", null, null, null, 1, "LOCAL", null, null),
                    StoredHistoryRow(
                        5,
                        "fifth",
                        "Five",
                        "Muse, A_B",
                        null,
                        null,
                        null,
                        1,
                        "LOCAL",
                        null,
                        null,
                        artistNames = listOf("Muse", "A_B"),
                    ),
                    StoredHistoryRow(
                        6,
                        "sixth",
                        "Six",
                        "Tyler, The Creator",
                        null,
                        null,
                        null,
                        1,
                        "LOCAL",
                        null,
                        null,
                        artistNames = listOf("Tyler, The Creator"),
                    ),
                )
            assertEquals(25_000L, rows.sumOf { it.playTimeMs ?: 0 })
            BlockedContent.blockArtist("two", "Artist Two")
            assertEquals(listOf("first", "fourth", "fifth", "sixth"), rows.visibleHistory().map { it.songId })
            BlockedContent.blockArtist("muse", "Muse")
            assertEquals(listOf("first", "fourth", "sixth"), rows.visibleHistory().map { it.songId })
            BlockedContent.blockArtist("tyler", "Tyler, The Creator")
            Settings.shared.dislikedSongIds = "first"
            assertEquals(listOf("fourth"), rows.visibleHistory().map { it.songId })
        } finally {
            Settings.replaceSharedForTest(null)
        }
    }

    @Test
    fun sqlArtistFilterMatchesDelimitedNamesLiterally() {
        val db = JdbcSQLiteDriver().open(":memory:")
        try {
            val matches =
                db.prepare(
                    "SELECT $HISTORY_SNAPSHOT_ARTIST_MATCH_SQL AS matched FROM (SELECT ? AS artistNamesJson, ? AS artists) AS blocked_snapshot",
                )
            matches.use { query ->
                fun match(
                    artists: String,
                    names: List<String>?,
                    blocked: String,
                ): Long {
                    query.bindText(1, Json.encodeToString(blocked))
                    query.bindText(2, blocked)
                    if (names == null) query.bindNull(3) else query.bindText(3, Json.encodeToString(names))
                    query.bindText(4, artists)
                    assertEquals(true, query.step())
                    return query.getLong(0).also { query.reset() }
                }
                assertEquals(0L, match("Museum of Love", listOf("Museum of Love"), "Muse"))
                assertEquals(1L, match("Muse, Museum of Love", listOf("Muse", "Museum of Love"), "mUsE"))
                assertEquals(1L, match("A%B, C_D", listOf("A%B", "C_D"), "A%B"))
                assertEquals(0L, match("A%B, C_D", listOf("A%B", "C_D"), "A_B"))
                assertEquals(1L, match("Tyler, The Creator", listOf("Tyler, The Creator"), "Tyler, The Creator"))
                assertEquals(0L, match("Tyler, The Creator", listOf("Tyler, The Creator"), "Tyler"))
                assertEquals(1L, match("Tyler, The Creator", null, "Tyler, The Creator"))
                assertEquals(0L, match("Tyler, The Creator", null, "Tyler"))
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun totalsIncludeEveryPlayAndOnlyKnownListeningTime() {
        val rows =
            List(10_001) { index ->
                StoredHistoryRow(
                    index.toLong(),
                    "song",
                    "Song",
                    "Artist",
                    null,
                    240,
                    null,
                    index.toLong(),
                    "LOCAL",
                    null,
                    if (index ==
                        0
                    ) {
                        12_345
                    } else {
                        null
                    },
                )
            }
        assertEquals(HistoryTotals(10_001, 12_345L), rows.historyTotals(0, Long.MAX_VALUE))
        assertEquals(HistoryTotals(1, 0), rows.historyTotals(10_000, Long.MAX_VALUE))
    }
}
