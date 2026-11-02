package com.metrolist.shared.db

import com.metrolist.shared.db.entities.AlbumEntity
import com.metrolist.shared.db.entities.ArtistEntity
import com.metrolist.shared.db.entities.CachedAudioEntity
import com.metrolist.shared.db.entities.Event
import com.metrolist.shared.db.entities.KIND_DOWNLOAD
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.db.entities.PlaylistSongMap
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.viewmodels.LibraryViewModel
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.json.Json
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UploadedLibrarySyncTest {
    @Test
    fun confirmedAbsenceRepairsOldUploadsWithoutDeletingLocalData() =
        withDatabase { database, library ->
            val dao = database.dao()
            val now = LocalDateTime(2026, 10, 1, 0, 0)
            val song =
                SongEntity(
                    "removed",
                    "Upload",
                    inLibrary = now,
                    isUploaded = true,
                    uploadEntityId = "entity",
                    isDownloaded = true,
                    dateDownload = now,
                    liked = true,
                    likedDate = now,
                    customTitle = "My title",
                    totalPlayTime = 1234,
                )
            val local = song.copy(id = "local", isLocal = true)
            val untracked = SongEntity("untracked", "Locally saved", inLibrary = now)
            dao.upsert(song)
            dao.upsert(local)
            dao.upsert(untracked)
            dao.upsert(PlaylistEntity("playlist", "My playlist", isLocal = true))
            dao.insert(PlaylistSongMap(playlistId = "playlist", songId = song.id))
            dao.insert(Event(songId = song.id, timestamp = now, playTime = 1234))
            val audio = Files.createTempFile("retained-upload", ".audio")
            val bytes = byteArrayOf(1, 2, 3)
            Files.write(audio, bytes)
            val download =
                CachedAudioEntity(
                    song.id,
                    song.title,
                    "Artist",
                    filePath = audio.toString(),
                    fileSize = bytes.size.toLong(),
                    cachedAt = 1,
                    lastAccessedAt = 1,
                    cacheLocation = audio.parent.toString(),
                    kind = KIND_DOWNLOAD,
                )
            dao.upsert(download)
            try {
                val current = SongItem("current", "Current upload", null, emptyList(), null, isUploaded = true)
                library.synchronizeRemote(database, listOf(current), emptyList(), emptyList(), reconcile = true)
                assertEquals(now, dao.getSongById(song.id)!!.song.inLibrary)
                val pending = Settings.shared.pendingRemoteLibraryRemovalKeysJson
                repeat(2) {
                    library.synchronizeRemote(database, emptyList(), emptyList(), emptyList(), reconcile = false)
                }
                assertEquals(pending, Settings.shared.pendingRemoteLibraryRemovalKeysJson)
                assertEquals(now, dao.getSongById(song.id)!!.song.inLibrary)

                library.synchronizeRemote(database, listOf(current), emptyList(), emptyList(), reconcile = true)
                assertEquals(song.copy(inLibrary = null), dao.getSongById(song.id)!!.song)
                assertEquals(local, dao.getSongById(local.id)!!.song)
                assertEquals(untracked, dao.getSongById(untracked.id)!!.song)
                assertEquals(
                    setOf("current", "local"),
                    dao
                        .uploadedSongsByNameAsc()
                        .first()
                        .map { it.song.id }
                        .toSet(),
                )
                assertEquals(1, dao.playlistSongs("playlist").first().size)
                assertEquals(1, dao.events().first().size)
                assertEquals(download, dao.cachedAudio(song.id))
                assertTrue(bytes.contentEquals(Files.readAllBytes(audio)))
            } finally {
                Files.deleteIfExists(audio)
            }
        }

    @Test
    fun reappearingUploadCancelsPendingRemovalAndEmptyLibraryCanRemoveItLater() =
        withDatabase { database, library ->
            val song = SongItem("upload", "Upload", null, emptyList(), null, isUploaded = true)
            library.synchronizeRemote(database, listOf(song), emptyList(), emptyList(), reconcile = true)
            library.synchronizeRemote(database, emptyList(), emptyList(), emptyList(), reconcile = true)
            library.synchronizeRemote(database, listOf(song), emptyList(), emptyList(), reconcile = true)
            library.synchronizeRemote(database, emptyList(), emptyList(), emptyList(), reconcile = true)
            assertTrue(
                database
                    .dao()
                    .getSongById(song.id)!!
                    .song.inLibrary != null,
            )
            library.synchronizeRemote(database, emptyList(), emptyList(), emptyList(), reconcile = true)
            assertNull(
                database
                    .dao()
                    .getSongById(song.id)!!
                    .song.inLibrary,
            )
            assertTrue(
                database
                    .dao()
                    .uploadedSongsByNameAsc()
                    .first()
                    .isEmpty(),
            )
        }

    @Test
    fun uploadedAlbumAndArtistBookmarksReconcileWithoutRemovingLocalCollections() =
        withDatabase { database, library ->
            val dao = database.dao()
            val now = LocalDateTime(2026, 10, 1, 0, 0)
            val album =
                AlbumEntity(
                    "upload-album",
                    title = "Album",
                    songCount = 1,
                    duration = 30,
                    lastUpdateTime = now,
                    bookmarkedAt = now,
                    isUploaded = true,
                )
            val artist = ArtistEntity("FEmusic_library_privately_owned_artist1", "Artist", lastUpdateTime = now, bookmarkedAt = now)
            val localAlbum = album.copy(id = "local-album", isLocal = true)
            val localArtist = artist.copy(id = "local-artist", isLocal = true)
            dao.upsert(album)
            dao.upsert(artist)
            dao.upsert(localAlbum)
            dao.upsert(localArtist)
            Settings.shared.lastRemoteLibraryItemKeysJson =
                Json.encodeToString(
                    setOf("album:${album.id}", "artist:${artist.id}", "album:${localAlbum.id}", "artist:${localArtist.id}"),
                )
            library.synchronizeRemote(database, emptyList(), emptyList(), emptyList(), reconcile = true)
            library.synchronizeRemote(database, emptyList(), emptyList(), emptyList(), reconcile = false)
            assertEquals(album, dao.album(album.id).first()!!.album)
            assertEquals(artist, dao.getArtistById(artist.id))
            library.synchronizeRemote(database, emptyList(), emptyList(), emptyList(), reconcile = true)
            assertEquals(album.copy(bookmarkedAt = null), dao.album(album.id).first()!!.album)
            assertEquals(artist.copy(bookmarkedAt = null), dao.getArtistById(artist.id))
            assertEquals(localAlbum, dao.album(localAlbum.id).first()!!.album)
            assertEquals(localArtist, dao.getArtistById(localArtist.id))
        }

    private fun withDatabase(block: suspend (MusicDatabase, LibraryViewModel) -> Unit) =
        runBlocking {
            Settings.replaceSharedForTest(Settings(MapSettings()))
            val path = Files.createTempFile("upload-library-sync", ".db")
            Files.delete(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            // Exercise persistence directly without starting background refreshes.
            val scope = CoroutineScope(Job().apply { cancel() })
            try {
                block(database, LibraryViewModel(scope))
            } finally {
                database.close()
                Files.deleteIfExists(path)
                Settings.replaceSharedForTest(null)
            }
        }
}
