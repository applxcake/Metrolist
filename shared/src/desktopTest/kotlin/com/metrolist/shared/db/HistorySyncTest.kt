package com.metrolist.shared.db

import com.metrolist.shared.api.YouTubeHistoryEntry
import com.metrolist.shared.db.entities.ArtistEntity
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HistorySyncTest {
    @Test
    fun unknownDatesNeitherInsertPlaysNorOverwriteKnownTimestamps() =
        runBlocking {
            val path = Files.createTempFile("history-unknown-date-", ".db")
            Files.delete(path)
            val db = getDesktopDatabaseBuilder(path.toFile()).build()
            try {
                val song = SongItem("song", "Title", null, emptyList(), null)
                val timestamp = 1_765_000_000_000L
                db.recordHistoryPlay(song, timestamp, source = "LOCAL", token = "known", playTimeMs = 15_000L)
                val known = db.historySyncIndex(listOf(YouTubeHistoryEntry(song, "some day", "known") to timestamp))
                val original = db.history()
                for (text in listOf("", "Earlier", "最近")) {
                    val estimate = estimateHistoryPlayedAtMs(text, 0, timestamp + 86_400_000L)
                    db.applyYouTubeHistoryEntry(YouTubeHistoryEntry(song, text, "known"), estimate, known)
                    db.applyYouTubeHistoryEntry(YouTubeHistoryEntry(song.copy(id = "new"), text, "new"), estimate, known)
                }
                assertEquals(original, db.history())
            } finally {
                db.close()
                Files.deleteIfExists(path)
            }
        }

    @Test
    fun snapshotEditsDetermineArtistAndAlbumStatsDespiteUnchangedCatalog() =
        runBlocking {
            val path = Files.createTempFile("history-edited-stats-", ".db")
            Files.delete(path)
            val db = getDesktopDatabaseBuilder(path.toFile()).build()
            try {
                val lead = ArtistTiny("lead", "Earth, Wind & Fire")
                val guest = ArtistTiny("guest", "Guest")
                val album = AlbumTiny("album-id", "Original album")
                val one = SongItem("one", "First", "cover", listOf(lead), album)
                val two = SongItem("two", "Second", "cover", listOf(lead, guest), album)
                val firstId = requireNotNull(db.recordHistoryPlay(one, 1_765_000_000_000L, playTimeMs = 10_000))
                db.recordHistoryPlay(two, 1_765_000_000_001L, playTimeMs = 20_000)
                assertEquals(setOf("Earth, Wind & Fire", "Guest"), db.historyArtistStatistics(0, Long.MAX_VALUE).map { it.name }.toSet())
                assertEquals(2, db.historyAlbumStatistics(0, Long.MAX_VALUE).single().playCount)
                db.updateHistoryEntry(firstId, "Edited", "Tyler, The Creator", "Edited album")
                val rows = db.history()
                assertEquals(
                    setOf("Tyler, The Creator", "Earth, Wind & Fire", "Guest"),
                    db
                        .historyArtistStatistics(0, Long.MAX_VALUE)
                        .map {
                            it.name
                        }.toSet(),
                )
                assertEquals(
                    10_000L,
                    db.historyArtistStatistics(0, Long.MAX_VALUE).single { it.name == "Tyler, The Creator" }.playTimeMs,
                )
                assertEquals(setOf("Edited album", "Original album"), db.historyAlbumStatistics(0, Long.MAX_VALUE).map { it.name }.toSet())
                assertEquals(null, rows.single { it.id == firstId }.albumId)
                assertEquals("album-id", rows.single { it.songId == "two" }.albumId)
            } finally {
                db.close()
                Files.deleteIfExists(path)
            }
        }

    @Test
    fun albumIdentityWithoutIdIncludesHistoricalArtistCredits() =
        runBlocking {
            val path = Files.createTempFile("history-album-identity-", ".db")
            Files.delete(path)
            val db = getDesktopDatabaseBuilder(path.toFile()).build()
            try {
                val title = "Greatest Hits"
                db.recordHistoryPlay(
                    SongItem("first", "Track", "first-cover", listOf(ArtistTiny("a", "Artist A")), AlbumTiny(null, title)),
                    1L,
                )
                db.recordHistoryPlay(
                    SongItem("second", "Track", "second-cover", listOf(ArtistTiny("b", "Artist B")), AlbumTiny(null, title)),
                    2L,
                )
                db.recordHistoryPlay(
                    SongItem("third", "Track", "third-cover", listOf(ArtistTiny("a", "Artist A")), AlbumTiny(null, title)),
                    3L,
                )
                db.recordHistoryPlay(
                    SongItem(
                        "featured",
                        "Track",
                        null,
                        listOf(ArtistTiny("a", "Artist A"), ArtistTiny("guest", "Guest")),
                        AlbumTiny(null, title),
                    ),
                    4L,
                )
                db.importHistorySources(
                    listOf(
                        "legacy" to
                            listOf(
                                StoredHistoryPlay(
                                    1,
                                    "legacy-featured",
                                    "Track",
                                    "Artist A, Guest",
                                    title,
                                    null,
                                    null,
                                    5L,
                                    "LOCAL",
                                    null,
                                    false,
                                ),
                            ),
                    ),
                )
                db.recordHistoryPlay(
                    SongItem("comma-name", "Track", null, listOf(ArtistTiny("earth", "Earth, Wind & Fire")), AlbumTiny(null, title)),
                    6L,
                )
                db.recordHistoryPlay(
                    SongItem("id-one", "Track", null, listOf(ArtistTiny("a", "Artist A")), AlbumTiny("same-id", title)),
                    7L,
                )
                db.recordHistoryPlay(
                    SongItem("id-two", "Track", null, listOf(ArtistTiny("b", "Artist B")), AlbumTiny("same-id", title)),
                    8L,
                )
                val groups = db.historyAlbumStatistics(0, Long.MAX_VALUE)
                assertEquals(listOf(1, 1, 2, 4), groups.map { it.playCount }.sorted())
                assertEquals("Artist A, Guest", groups.single { it.playCount == 4 }.artists)
                assertEquals("Artist B", groups.single { it.playCount == 2 }.artists)
            } finally {
                db.close()
                Files.deleteIfExists(path)
            }
        }

    @Test
    fun artistArtworkPrefersCatalogImageAndFallsBackToPlayArt() =
        runBlocking {
            val path = Files.createTempFile("history-artist-art-", ".db")
            Files.delete(path)
            val db = getDesktopDatabaseBuilder(path.toFile()).build()
            try {
                db.recordHistoryPlay(SongItem("song", "Track", "cover", listOf(ArtistTiny("artist-id", "Artist")), null), 1L)
                db.recordHistoryPlay(SongItem("other", "Track", "wrong-cover", listOf(ArtistTiny("other-id", "Artist")), null), 2L)
                db.dao().upsert(ArtistEntity("other-id", "Artist", thumbnailUrl = "unrelated-portrait"))
                assertEquals("cover", db.historyArtistStatistics(1L, 1L, true).single().thumbnailUrl)
                db.dao().upsert(ArtistEntity("artist-id", "Artist", thumbnailUrl = "portrait"))
                assertEquals("portrait", db.historyArtistStatistics(1L, 1L, true).single().thumbnailUrl)
                db.updateHistoryEntry(db.history().single { it.songId == "song" }.id, "Track", "Unknown", null)
                assertEquals("cover", db.historyArtistStatistics(1L, 1L, true).single().thumbnailUrl)
            } finally {
                db.close()
                Files.deleteIfExists(path)
            }
        }

    @Test
    fun localPlayPersistsMeasuredListeningTimeIndependentlyOfTrackDuration() =
        runBlocking {
            val path = Files.createTempFile("history-local-", ".db")
            Files.delete(path)
            val db = getDesktopDatabaseBuilder(path.toFile()).build()
            try {
                val song = SongItem("song", "Title", null, emptyList(), null, duration = 240)
                db.recordHistoryPlay(song, 1_765_000_000_000L, playTimeMs = 30_000L)
                assertEquals(30_000L, db.history().single().playTimeMs)
                assertEquals(240L, db.history().single().duration)
                assertEquals(30_000L, db.historyStatisticsTotals(0, Long.MAX_VALUE).playTimeMs)
            } finally {
                db.close()
                Files.deleteIfExists(path)
            }
        }

    @Test
    fun batchCacheTracksRefinedDatesAndRealIds() =
        runBlocking {
            val path = Files.createTempFile("history-sync-batch-", ".db")
            Files.delete(path)
            val db = getDesktopDatabaseBuilder(path.toFile()).build()
            try {
                val song = SongItem("song", "Title", null, emptyList(), null, duration = 240)
                val start = 1_765_000_000_000L
                val first = YouTubeHistoryEntry(song, "some day", "first")
                db.recordHistoryPlay(song, start, source = "LOCAL", token = "first", playTimeMs = 15_000L)
                val known = db.historySyncIndex(listOf(first to start))
                val firstId = db.history().single().id
                db.applyYouTubeHistoryEntry(first, start + 86_400_000L, known)
                assertEquals(firstId, db.history().single().id)
                assertEquals(start + 86_400_000L, db.history().single().playedAt)
                assertEquals("YOUTUBE", db.history().single().source)
                assertEquals(15_000L, db.history().single().playTimeMs)
                db.applyYouTubeHistoryEntry(first.copy(feedbackToken = null), start + 86_410_000L, known)
                assertEquals(1, db.history().size)

                db.applyYouTubeHistoryEntry(first.copy(feedbackToken = "second"), start + 2 * 86_400_000L, known)
                val second = db.history().first { it.remoteFeedbackToken == "second" }
                assertEquals(db.history().first { it.remoteFeedbackToken == "second" }.id, second.id)
                db.applyYouTubeHistoryEntry(first.copy(feedbackToken = "second"), start + 3 * 86_400_000L, known)
                db.applyYouTubeHistoryEntry(first.copy(feedbackToken = null), start + 3 * 86_400_000L, known)
                assertEquals(2, db.history().size)
                assertEquals(start + 3 * 86_400_000L, db.history().first { it.id == second.id }.playedAt)
            } finally {
                db.close()
                Files.deleteIfExists(path)
            }
        }

    @Test
    fun tokenRefreshAndDayDedupNeverInferListeningTimeFromDuration() =
        runBlocking {
            val path = Files.createTempFile("history-sync-", ".db")
            Files.delete(path)
            val db = getDesktopDatabaseBuilder(path.toFile()).build()
            try {
                val song = SongItem("song", "Title", null, emptyList(), null, duration = 240)
                val first = YouTubeHistoryEntry(song, "one day ago", "token")
                val start = 1_765_000_000_000L
                db.applyYouTubeHistoryEntry(first, start)
                assertEquals(1, db.history().size)
                assertNull(db.history().single().playTimeMs)
                db.applyYouTubeHistoryEntry(first, start + 90_000L)
                assertEquals(start + 90_000L, db.history().single().playedAt)
                db.applyYouTubeHistoryEntry(first.copy(feedbackToken = "another"), start + 120_000L)
                assertEquals(2, db.history().size)
                db.applyYouTubeHistoryEntry(first.copy(feedbackToken = null), start + 180_000L)
                assertEquals(2, db.history().size)
                db.applyYouTubeHistoryEntry(first.copy(feedbackToken = "next-day"), start + 86_400_000L)
                assertEquals(3, db.history().size)
                assertEquals(0L, db.history().sumOf { it.playTimeMs ?: 0L })
            } finally {
                db.close()
                Files.deleteIfExists(path)
            }
        }
}
