package com.metrolist.shared.storage

import com.metrolist.shared.db.cacheRemotePlaylist
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.db.entities.PlaylistSongMap
import com.metrolist.shared.db.getDesktopDatabaseBuilder
import com.metrolist.shared.db.upsertHistorySong
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.SongLikeState
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

class DownloadedPlaylistMembershipTest {
    @Test
    fun persistedIntentObservesLocalEditsRemoteRefreshAndLikesWithoutTheGlobalPreference() =
        runBlocking {
            val path = Files.createTempFile("downloaded-playlist-membership", ".db")
            Files.delete(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            val scope = CoroutineScope(coroutineContext + SupervisorJob())
            val changes = Channel<Pair<String, List<String>>>(Channel.UNLIMITED)
            val backing = MapSettings()
            Settings.replaceSharedForTest(Settings(backing))
            SongLikeState.refreshFromSettings()
            try {
                database.dao().insert(PlaylistEntity(id = "LPlocal", name = "Local", isLocal = true))
                database.dao().insert(PlaylistEntity(id = "LPstored", name = "Remote", browseId = "PLremote"))
                DownloadedPlaylists.track("LPlocal")
                DownloadedPlaylists.track("VLPLremote")
                DownloadedPlaylists.track("auto:liked")
                Settings.replaceSharedForTest(Settings(backing))
                DownloadedPlaylists.observe(scope, database) { id, songs -> changes.send(id to songs.map(SongItem::id)) }

                suspend fun awaitMembers(
                    id: String,
                    members: List<String>,
                ) {
                    withTimeout(10_000) {
                        while (changes.receive() != id to members) { /* Wait for Room's committed membership. */ }
                    }
                }
                awaitMembers("LPlocal", emptyList())
                assertEquals(emptyList(), DownloadedPlaylists.songs("LPmissing", database))
                val local = SongItem("local-member", "Local member", null, emptyList(), null)
                database.dao().upsertHistorySong(local)
                database.dao().insert(PlaylistSongMap(playlistId = "LPlocal", songId = local.id, position = 0))
                awaitMembers("LPlocal", listOf(local.id))
                assertEquals(listOf(local.id), DownloadedPlaylists.songs("LPlocal", database).map(SongItem::id))

                val remote = local.copy(id = "remote-member")
                database.cacheRemotePlaylist("PLremote", PlaylistItem("PLremote", "Remote", null), listOf(remote))
                awaitMembers("PLremote", listOf(remote.id))
                SongLikeState.replaceLikesFromRemote(listOf(local))
                awaitMembers("LM", listOf(local.id))
            } finally {
                scope.coroutineContext.job.cancelAndJoin()
                database.close()
                SongLikeState.replaceLikesFromRemote(emptyList())
                Settings.replaceSharedForTest(null)
                Files.deleteIfExists(path)
            }
        }
}
