package com.metrolist.shared.db

import com.metrolist.shared.api.YouTubeHistoryEntry
import com.metrolist.shared.db.entities.HistorySnapshot
import com.metrolist.shared.db.entities.SongAlbumMap
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.AlbumPage
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HistoryQueryTest {
    private fun databaseTest(block: suspend (MusicDatabase) -> Unit) =
        runBlocking {
            Settings.replaceSharedForTest(Settings(MapSettings()))
            val directory = Files.createTempDirectory("history-query")
            val database = getDesktopDatabaseBuilder(directory.resolve("music.db").toFile()).build()
            try {
                block(database)
            } finally {
                database.close()
                directory.toFile().deleteRecursively()
                Settings.replaceSharedForTest(null)
            }
        }

    @Test
    fun storedAlbumUnionsMappedAndDirectMembershipWithStableOrdering() =
        databaseTest { db ->
            val target = AlbumTiny("album", "Album")
            val first = SongItem("first", "First", null, emptyList(), target)
            val second = first.copy(id = "second")
            db.storeAlbumPage(AlbumPage(AlbumItem("album", "Album", null, emptyList()), listOf(second, first)))
            db.dao().upsertHistorySong(first.copy(id = "direct-one"))
            db.dao().upsertHistorySong(first.copy(id = "direct-two"))
            db.dao().upsertHistorySong(first.copy(id = "unrelated", album = AlbumTiny("other", "Other")))
            assertEquals(
                listOf("second", "first", "direct-one", "direct-two"),
                db
                    .dao()
                    .storedAlbumSongs("album")
                    .first()
                    .map { it.id },
            )
            db.dao().upsert(SongAlbumMap("first", "album", 0))
            assertEquals(
                listOf("second", "first", "direct-one", "direct-two"),
                db
                    .dao()
                    .storedAlbumSongs("album")
                    .first()
                    .map { it.id },
            )
            assertEquals(
                listOf("unrelated"),
                db
                    .dao()
                    .storedAlbumSongs("other")
                    .first()
                    .map { it.id },
            )
        }

    @Test
    fun countsAndSnapshotsMatchExistingStatisticsIncludingHistoricalEdits() =
        databaseTest { db ->
            val song = SongItem("song", "Song", "cover", listOf(ArtistTiny("artist", "Earth, Wind & Fire")), AlbumTiny("album", "Album"))
            repeat(12) { db.recordHistoryPlay(song, 1000L + it, playTimeMs = 20L) }
            db.recordHistoryPlay(song.copy(id = "other"), 1100, source = "YOUTUBE")
            val edited = requireNotNull(db.recordHistoryPlay(song, 1200, playTimeMs = 40))
            db.updateHistoryEntry(edited, "Earlier title", "Tyler, The Creator", "Earlier album")
            BlockedContent.blockArtist("edited", "Tyler, The Creator")
            assertEquals(mapOf("song" to 12), db.collectionPlayCounts(listOf("song", "absent")).first())
            assertEquals(emptyMap(), db.collectionPlayCounts(emptyList()).first())
            assertEquals(
                historySongStats(
                    db
                        .dao()
                        .events()
                        .visibleHistoryEvents()
                        .first(),
                ).associate { it.first.id to it.second },
                db.collectionPlayCounts().first(),
            )
            for (catalog in listOf(false, true)) {
                val snapshot = db.historyStatisticsSnapshot(1005, 1300, catalog, false)
                assertEquals(db.historySongStatistics(1005, 1300, catalog), snapshot.songs)
                assertEquals(db.historyArtistStatistics(1005, 1300, catalog), snapshot.artists)
                assertEquals(db.historyAlbumStatistics(1005, 1300, catalog), snapshot.albums)
                assertEquals(db.historyStatisticsTotals(1005, 1300, catalog), snapshot.totals)
                assertEquals(db.historyTimeBuckets(1005, 1300, false, false, catalog), snapshot.daily)
                assertEquals(db.historyTimeBuckets(1005, 1300, true, false, catalog), snapshot.hourly)
            }
        }

    @Test
    fun aggregateVisibilityKeepsUnicodeNamesAndSnapshotArtistIdMatching() =
        databaseTest { db ->
            val song = SongItem("song", "Song", null, listOf(ArtistTiny("artist", "BJÖRK")), null)
            db.recordHistoryPlay(song, 1000, playTimeMs = 10)
            BlockedContent.blockArtist("different", "björk")
            assertEquals(emptyMap(), db.collectionPlayCounts().first())
            assertEquals(emptyList(), db.recentVisibleHistory(100))
            BlockedContent.unblockArtist("different")
            BlockedContent.blockArtist("artist", "Outdated saved name")
            assertEquals(
                emptyList(),
                db
                    .dao()
                    .events()
                    .visibleHistoryEvents()
                    .first(),
            )
            assertEquals(emptyMap(), db.collectionPlayCounts().first())
            assertEquals(emptyList(), db.recentVisibleHistory(100, catalogArtistIds = true))
            assertEquals(1, db.recentVisibleHistory(100).size)
        }

    @Test
    fun mobileStatisticsKeepTimeRankingAndDistinctArtistIdentities() =
        databaseTest { db ->
            val first = SongItem("one", "One", "one-cover", listOf(ArtistTiny("artist-one", "Same name")), AlbumTiny("a", "Album"))
            val second = first.copy(id = "two", title = "Two", artists = listOf(ArtistTiny("artist-two", "Same name")))
            repeat(5) { db.recordHistoryPlay(first, 1000L + it, playTimeMs = 10) }
            db.recordHistoryPlay(second, 2000, playTimeMs = 100)
            db.recordHistoryPlay(first.copy(id = "unknown"), 3000, source = "YOUTUBE")
            val events =
                db
                    .dao()
                    .events()
                    .visibleHistoryEvents()
                    .first()
            val snapshot = db.mobileHistoryStatisticsSnapshot(0, Long.MAX_VALUE)
            assertEquals(historySongStats(events).map { it.first.id to it.second }, snapshot.songs.map { it.songId to it.playCount })
            assertEquals(historyArtistStats(events).map { it.first.id to it.second }, snapshot.artists.map { it.id to it.playCount })
            assertEquals(historyAlbumStats(events).map { it.id to it.playCount }, snapshot.albums.map { it.id to it.playCount })
            assertEquals(listOf("two", "one", "unknown"), db.mostPlayedHistorySongs().first().map { it.id })
            assertEquals(150L, snapshot.totals.playTimeMs)
        }

    @Test
    fun keysetPagesRetainTimestampTiesAndSkipBlockedRowsWithoutTruncation() =
        databaseTest { db ->
            val song = SongItem("visible", "Visible", null, emptyList(), null)
            db.withDatabaseTransaction {
                repeat(305) { db.recordHistoryPlay(song, 1000, playTimeMs = 1) }
                repeat(310) { db.recordHistoryPlay(song.copy(id = "blocked"), 2000, playTimeMs = 1) }
                db.recordHistoryPlay(song, 500, playTimeMs = 1)
            }
            Settings.shared.dislikedSongIds = "blocked"
            val expected = db.history().visibleHistory()
            val loaded = mutableListOf<StoredHistoryRow>()
            var cursor: HistoryCursor? = null
            do {
                val page = db.recentVisibleHistory(100, before = cursor)
                loaded += page
                cursor = page.lastOrNull()?.let { HistoryCursor(it.playedAt, it.id) }
            } while (page.size == 100)
            assertEquals(expected, loaded)
            assertEquals(306, loaded.map { it.id }.distinct().size)
            assertEquals(305, db.recentVisibleHistory(Int.MAX_VALUE, 1000, 1000).size)
        }

    @Test
    fun mostPlayedUsesWindowOnceAndWidgetIncludesLaterPlays() =
        databaseTest { db ->
            val a = SongItem("a", "A", "a-cover", emptyList(), null)
            val b = a.copy(id = "b", thumbnail = "b-cover")
            db.recordHistoryPlay(a, 1000, playTimeMs = 500)
            db.recordHistoryPlay(a, 2000, playTimeMs = 10)
            db.recordHistoryPlay(b, 2001, playTimeMs = 20)
            db.recordHistoryPlay(a, 2002, source = "YOUTUBE")
            assertEquals(
                listOf("b", "a"),
                db
                    .dao()
                    .mostPlayedSongs(1000, toTimeStamp = 2002)
                    .first()
                    .map { it.id },
            )
            assertEquals(
                listOf("a"),
                db
                    .dao()
                    .mostPlayedSongs(1000, limit = 1, offset = 1, toTimeStamp = 2002)
                    .first()
                    .map { it.id },
            )
            assertEquals(
                "a",
                db
                    .dao()
                    .topWidgetSong()
                    .first()
                    .single()
                    .id,
            )
            db.recordHistoryPlay(b, 2_000_000_000_000L, playTimeMs = 1000)
            assertEquals(
                "b",
                db
                    .dao()
                    .topWidgetSong()
                    .first()
                    .single()
                    .id,
            )
        }

    @Test
    fun syncProjectionHonorsSnapshotTokenPrecedenceAndSkipsNoOpWrites() =
        databaseTest { db ->
            val song = SongItem("song", "Song", null, emptyList(), null)
            val start = 1_765_000_000_000L
            val id = requireNotNull(db.recordHistoryPlay(song, start, source = "YOUTUBE", token = "catalog-token", remoteSynced = true))
            db.dao().insert(HistorySnapshot(id, "Snapshot", "", null, null, null, "snapshot-token"))
            val incoming = YouTubeHistoryEntry(song, "Today", "snapshot-token")
            val index = db.historySyncIndex(listOf(incoming to start))
            assertEquals(id, index.find("snapshot-token")?.id)
            assertNull(index.find("catalog-token"))
            assertFalse(db.applyYouTubeHistoryEntry(incoming, start, index))
            assertTrue(db.applyYouTubeHistoryEntry(incoming, start + 86_400_000, index))
            assertFalse(db.applyYouTubeHistoryEntry(incoming.copy(feedbackToken = "other"), start + 86_400_000, index))
            assertEquals(1, db.dao().eventCount().first())
        }
}
