package com.metrolist.shared.db

import com.metrolist.shared.model.PlaylistItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlaylistSyncTest {
    @Test
    fun syncMakesExistingAccountPlaylistsAvailableWithoutDuplicates() =
        runBlocking {
            val path = Files.createTempFile("metrolist-playlist-sync", ".db")
            Files.deleteIfExists(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            try {
                val remote =
                    PlaylistItem(
                        id = "VLremote",
                        title = "Remote playlist",
                        thumbnail = "https://example.com/cover.jpg",
                        songCount = "12",
                        isEditable = true,
                    )
                database.syncRemotePlaylists(listOf(remote))
                database.syncRemotePlaylists(listOf(remote.copy(title = "Renamed")))

                val playlists = database.dao().allPlaylists().first()
                assertEquals(1, playlists.size)
                assertEquals("remote", playlists.single().browseId)
                assertEquals("Renamed", playlists.single().name)
                assertTrue(playlists.single().isEditable)
            } finally {
                database.close()
                Files.deleteIfExists(path)
            }
        }
}
