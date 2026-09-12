package com.metrolist.shared.db

import androidx.room.useWriterConnection
import androidx.sqlite.SQLiteException
import com.metrolist.shared.db.entities.ArtistEntity
import com.metrolist.shared.db.entities.Event
import com.metrolist.shared.db.entities.SongArtistMap
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class HistorySongPersistenceTest {
    @Test
    fun failedMetadataEditRollsBackTheSongAndArtistMappingsBeforeRetry() =
        runBlocking {
            val path = Files.createTempFile("metrolist-history-edit", ".db")
            Files.deleteIfExists(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            try {
                val dao = database.dao()
                val original = SongEntity("song", "Original", albumName = "Album", liked = true)
                val song = original.copy(title = "Retitled")
                val maps = listOf(SongArtistMap(song.id, "original-artist", 0), SongArtistMap(song.id, "featured-artist", 1))
                dao.upsert(original)
                dao.upsert(ArtistEntity(maps[0].artistId, "Original artist"))
                dao.upsert(ArtistEntity(maps[1].artistId, "Featured artist"))
                maps.forEach { dao.upsert(it) }
                database.updateHistorySong(song.id, song.title, "Original artist, Featured artist", song.albumName)
                assertEquals(song, dao.getSongById(song.id)?.song)
                assertEquals(maps, dao.songArtistMap(song.id).sortedBy { it.position })
                database.useWriterConnection { connection ->
                    connection.usePrepared(
                        """
                        CREATE TRIGGER fail_history_edit BEFORE INSERT ON song_artist_map
                        WHEN NEW.artistId = 'LH:song'
                        BEGIN SELECT RAISE(ABORT, 'history edit failure'); END
                        """.trimIndent(),
                    ) { it.step() }
                }
                assertFailsWith<SQLiteException> {
                    database.updateHistorySong(song.id, "Edited", " New artist ", "New album")
                }
                assertEquals(song, dao.getSongById(song.id)?.song)
                assertEquals(maps, dao.songArtistMap(song.id).sortedBy { it.position })
                assertNull(dao.getArtistById("LH:song"))

                database.useWriterConnection { connection ->
                    connection.usePrepared("DROP TRIGGER fail_history_edit") { it.step() }
                }
                database.updateHistorySong(song.id, "Edited", " New artist ", "New album")
                assertEquals(song.copy(title = "Edited", albumName = "New album"), dao.getSongById(song.id)?.song)
                assertEquals(listOf(SongArtistMap(song.id, "LH:song", 0)), dao.songArtistMap(song.id))
                assertEquals("New artist", dao.getArtistById("LH:song")?.name)

                database.updateHistorySong(song.id, "Edited", " ", null)
                assertEquals(emptyList(), dao.songArtistMap(song.id))
                assertNull(dao.getSongById(song.id)?.song?.albumName)
            } finally {
                database.close()
                Files.deleteIfExists(path)
            }
        }

    @Test
    fun failedRemoteDeletionRetainsLocalHistoryForRetry() =
        runBlocking {
            val path = Files.createTempFile("metrolist-history-delete", ".db")
            Files.deleteIfExists(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            try {
                val dao = database.dao()
                dao.upsert(SongEntity("song", "Song"))
                val remote = Event(1, "song", LocalDateTime(2026, 1, 1, 0, 0), 30_000L, remoteFeedbackToken = "feedback")
                val local = remote.copy(id = 2, remoteFeedbackToken = null)
                dao.insert(remote)
                dao.insert(local)
                val events = listOf(remote, local)
                assertFailsWith<IllegalStateException> {
                    database.deleteHistoryEvents(events) { error("Remote request failed") }
                }
                assertEquals(2, dao.eventCount().first())
                database.deleteHistoryEvents(events) { tokens ->
                    assertEquals(listOf("feedback"), tokens)
                    assertEquals(2, dao.eventCount().first())
                }
                assertEquals(0, dao.eventCount().first())
                dao.insert(remote)
                database.deleteHistoryEvents(listOf(remote))
                assertEquals(0, dao.eventCount().first())
            } finally {
                database.close()
                Files.deleteIfExists(path)
            }
        }

    @Test
    fun albumStatisticsIncludeHistoryWithoutLibraryAlbumRelations() =
        runBlocking {
            val path = Files.createTempFile("metrolist-album-history", ".db")
            Files.deleteIfExists(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            try {
                val dao = database.dao()
                database.withDatabaseTransaction {
                    listOf("album-a", "album-a", "album-b", null).forEachIndexed { index, albumId ->
                        val song =
                            SongItem(
                                id = "song-$index",
                                title = "Song $index",
                                thumbnail = "artwork-$index.jpg",
                                artists = listOf(ArtistTiny("artist", "Artist")),
                                album = albumId?.let { AlbumTiny(it, it) },
                            )
                        dao.upsertHistorySong(song)
                        dao.insert(Event(index + 1L, song.id, LocalDateTime(2026, 1, 1, 0, 0), (index + 1) * (index + 1) * 30_000L))
                    }
                }
                val events = dao.events().first()
                events.forEach { assertNull(it.song.album) }
                val albums = historyAlbumStats(events)
                assertEquals(listOf("album-b", "album-a"), albums.map { it.id })
                val album = albums.first { it.id == "album-a" }
                assertEquals("album-a", album.title)
                assertEquals(2, album.playCount)
                assertEquals(150_000L, album.playTime)
                assertNotNull(album.thumbnailUrl)
                assertEquals(listOf("artist"), album.artists.map { it.id })
                assertEquals(3, albums.sumOf { it.playCount })
                assertEquals(listOf("album-b"), historyAlbumStats(events.filter { it.song.id == "song-2" }).map { it.id })
            } finally {
                database.close()
                Files.deleteIfExists(path)
            }
        }

    @Test
    fun skeletalPlaysReuseCanonicalArtistsAndRemoveReplacedPlaceholders() =
        runBlocking {
            val path = Files.createTempFile("metrolist-history", ".db")
            Files.deleteIfExists(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            try {
                val dao = database.dao()
                val stored = SongEntity("song", "Stored title", duration = 245, liked = true, isEpisode = true)
                database.withDatabaseTransaction {
                    dao.upsert(stored)
                    dao.upsert(ArtistEntity("UC-real", "Artist", thumbnailUrl = "stored.jpg"))
                    dao.upsert(ArtistEntity("LH:song:0", "Artist", isLocal = true))
                    dao.upsert(ArtistEntity("unknown", "Unknown", isLocal = true))
                    dao.upsert(SongArtistMap("song", "UC-real", 0))
                    dao.upsert(SongArtistMap("song", "LH:song:0", 0))
                    dao.upsert(SongArtistMap("song", "unknown", 0))
                    dao.upsertHistorySong(SongItem("song", "Sparse title", null, listOf(ArtistTiny(null, "Artist")), album = null))
                }
                val result = assertNotNull(dao.getSongById("song"))
                assertEquals(stored, result.song)
                assertEquals(listOf(SongArtistMap("song", "UC-real", 0)), result.artistMaps)
                assertEquals("stored.jpg", result.artists.single().thumbnailUrl)

                database.withDatabaseTransaction {
                    dao.upsertHistorySong(SongItem("song", "Sparse title", null, emptyList(), album = null))
                }
                assertEquals(result.artistMaps, dao.getSongById("song")?.artistMaps)
            } finally {
                database.close()
                Files.deleteIfExists(path)
            }
        }
}
