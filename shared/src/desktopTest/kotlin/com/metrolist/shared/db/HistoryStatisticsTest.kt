package com.metrolist.shared.db

import com.metrolist.shared.db.entities.Event
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class HistoryStatisticsTest {
    @Test
    fun aggregatesUncappedHistoryWithPeriodAndSnapshotVisibility() =
        runBlocking {
            Settings.replaceSharedForTest(Settings(MapSettings()))
            val path = Files.createTempFile("history-statistics", ".db")
            Files.delete(path)
            val db = getDesktopDatabaseBuilder(path.toFile()).build()
            try {
                val start = 1_765_000_000_000L
                val song =
                    SongItem("song", "Title", "cover", listOf(ArtistTiny("artist", "Earth, Wind & Fire")), AlbumTiny("album", "Album"))
                db.withDatabaseTransaction {
                    db.dao().upsertHistorySong(song)
                    repeat(10_001) { index ->
                        db.dao().insert(
                            Event(
                                songId = song.id,
                                timestamp = Instant.fromEpochMilliseconds(start + index).toLocalDateTime(TimeZone.UTC),
                                playTime = 10L,
                            ),
                        )
                    }
                }
                val edited = requireNotNull(db.recordHistoryPlay(song, start + 20_000, playTimeMs = 23L))
                db.updateHistoryEntry(edited, "Past title", "Tyler, The Creator", "Past album")
                db.recordHistoryPlay(song, start - 1, playTimeMs = 999L)
                db.recordHistoryPlay(song, start + 30_000, source = "YOUTUBE")
                val until = start + 30_000
                assertEquals(HistoryTotals(10_003, 100_033L), db.historyStatisticsTotals(start, until, true))
                val songs = db.historySongStatistics(start, until, true)
                assertEquals(10_003, songs.single().playCount)
                assertEquals("Title", songs.single().title)
                val artists = db.historyArtistStatistics(start, until, true).associateBy { it.name }
                assertEquals(10_002, artists.getValue("Earth, Wind & Fire").playCount)
                assertEquals(23L, artists.getValue("Tyler, The Creator").playTimeMs)
                assertEquals(setOf("Album", "Past album"), db.historyAlbumStatistics(start, until, true).map { it.name }.toSet())
                assertEquals(
                    10_003,
                    db.historyTimeBuckets(start, until, hourly = false, localTime = false, catalogArtistIds = true).sumOf { it.playCount },
                )
                BlockedContent.blockArtist("edited-artist", "Tyler, The Creator")
                assertEquals(HistoryTotals(10_002, 100_010L), db.historyStatisticsTotals(start, until, true))
                Settings.shared.blockedSongIds = (0..1200).joinToString(",") { "blocked-$it" }
                Settings.shared.blockedArtistIds = (0..1200).joinToString(",") { "artist-$it" }
                assertEquals(HistoryTotals(10_002, 100_010L), db.historyStatisticsTotals(start, until, true))
                assertEquals(10_002, db.historySongStatistics(start, until, true).sumOf { it.playCount })
                assertEquals(10_002, db.historyTimeBuckets(start, until, false, false, true).sumOf { it.playCount })
                Settings.shared.dislikedSongIds = "song"
                assertEquals(HistoryTotals(0, 0L), db.historyStatisticsTotals(start, until, true))
            } finally {
                db.close()
                Files.deleteIfExists(path)
                Settings.replaceSharedForTest(null)
            }
        }
}
