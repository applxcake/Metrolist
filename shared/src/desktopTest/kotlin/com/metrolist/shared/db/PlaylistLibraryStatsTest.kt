package com.metrolist.shared.db

import com.metrolist.shared.db.entities.AlbumEntity
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.db.entities.PlaylistSongMap
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.PodcastLibrary
import com.metrolist.shared.viewmodels.LibraryViewModel
import com.metrolist.shared.viewmodels.hydrateSongLibraryTimestamps
import com.metrolist.shared.viewmodels.mergeLibraryItems
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class PlaylistLibraryStatsTest {
    @Test
    fun loadsCountsAndPlaytimeForAllPlaylistsInOneAggregate() =
        runBlocking {
            val path = Files.createTempFile("metrolist-playlist-library-stats", ".db")
            Files.deleteIfExists(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            val scope = CoroutineScope(StandardTestDispatcher())
            try {
                val dao = database.dao()
                dao.upsert(PlaylistEntity(id = "filled", name = "Filled", isLocal = true, remoteSongCount = 1))
                dao.upsert(PlaylistEntity(id = "empty", name = "Empty", isLocal = true, remoteSongCount = 5))
                val songAddedAt = LocalDateTime(2026, 1, 3, 4, 5)
                dao.upsert(
                    SongEntity(id = "one", title = "One", thumbnailUrl = "first-cover", totalPlayTime = 120, inLibrary = songAddedAt),
                )
                dao.upsert(SongEntity(id = "two", title = "Two", thumbnailUrl = "second-cover", totalPlayTime = -10))
                dao.upsert(SongEntity(id = "episode", title = "Episode", isEpisode = true, inLibrary = songAddedAt))
                PodcastLibrary.synchronize(database, emptyList(), listOf(EpisodeItem("episode", "Episode", null)))
                assertEquals(songAddedAt, dao.getSongById("episode")?.song?.inLibrary)
                dao.insert(PlaylistSongMap(playlistId = "filled", songId = "one", position = 0))
                dao.insert(PlaylistSongMap(playlistId = "filled", songId = "two", position = 1))

                val stats = dao.playlistLibraryStats(listOf("filled", "empty")).associateBy { it.playlistId }

                assertEquals(2, stats.getValue("filled").songCount)
                assertEquals(120L, stats.getValue("filled").playtime)
                assertEquals(0, stats.getValue("empty").songCount)
                assertNull(stats.getValue("empty").playtime)

                val expectedSongTimestamp = songAddedAt.toInstant(TimeZone.UTC).toEpochMilliseconds()
                val timestampedSongs =
                    hydrateSongLibraryTimestamps(
                        database,
                        List(999) { SongItem("missing-$it", "Missing", null, emptyList(), null) } +
                            listOf(
                                SongItem("one", "One", null, emptyList(), null),
                                EpisodeItem("episode", "Episode", null),
                            ),
                    )
                val expectedTimestamps = List<Long?>(999) { null } + listOf(expectedSongTimestamp, expectedSongTimestamp)
                assertEquals(expectedTimestamps, timestampedSongs.map { it.libraryAddedAt })
                assertEquals(expectedTimestamps, timestampedSongs.map { it.libraryUpdatedAt })

                dao.upsert(PlaylistEntity(id = "remote", name = "Remote", browseId = "PLremote"))
                dao.upsert(PlaylistEntity(id = "known", name = "Known", browseId = "PLknown", remoteSongCount = 7))
                dao.insert(PlaylistSongMap(playlistId = "known", songId = "one", position = 0))
                val chooserCounts = dao.editablePlaylistsByCreateDateAsc().first().associate { it.id to it.songCount }
                assertEquals(2, chooserCounts.getValue("filled"), "Local membership must replace a stale stored count")
                assertEquals(0, chooserCounts.getValue("empty"), "An empty local playlist must not retain a stale count")
                assertEquals(7, chooserCounts.getValue("known"), "A partial local membership must not replace the remote total")
                dao.upsert(
                    AlbumEntity(
                        id = "album",
                        title = "Album",
                        songCount = 0,
                        duration = 0,
                        bookmarkedAt = LocalDateTime(2026, 1, 1, 0, 0),
                    ),
                )
                val local = LibraryViewModel(scope).loadLocalItems(database)
                val playlists = local.filterIsInstance<PlaylistItem>().associateBy { it.id }
                assertEquals("2", playlists.getValue("filled").songCount)
                assertEquals("0", playlists.getValue("empty").songCount)
                assertEquals(listOf("first-cover", "second-cover"), playlists.getValue("filled").artworkThumbnails)
                assertEquals(emptyList(), playlists.getValue("empty").artworkThumbnails)
                assertEquals(emptyList(), playlists.getValue("PLknown").artworkThumbnails)
                assertEquals("7", playlists.getValue("PLknown").songCount)
                assertNotNull(playlists.getValue("PLknown").libraryAddedAt)
                assertNotNull(playlists.getValue("PLknown").libraryUpdatedAt)
                assertNull(playlists.getValue("PLremote").songCount)
                assertNull(local.filterIsInstance<AlbumItem>().single().songCount)
                assertNotNull(local.filterIsInstance<AlbumItem>().single().libraryAddedAt)
                assertEquals(expectedSongTimestamp, local.filterIsInstance<EpisodeItem>().single().libraryAddedAt)
                val merged =
                    mergeLibraryItems(
                        local,
                        listOf(
                            PlaylistItem(id = "PLremote", title = "Remote", thumbnail = null, songCount = "25"),
                            AlbumItem(id = "album", title = "Album", thumbnail = null, artists = emptyList(), songCount = 12),
                        ),
                    )
                assertEquals("25", merged.filterIsInstance<PlaylistItem>().first { it.id == "PLremote" }.songCount)
                assertEquals(12, merged.filterIsInstance<AlbumItem>().single().songCount)
            } finally {
                scope.cancel()
                database.close()
                Files.deleteIfExists(path)
            }
        }
}
