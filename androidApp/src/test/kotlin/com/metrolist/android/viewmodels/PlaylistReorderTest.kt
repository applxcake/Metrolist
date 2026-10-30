package com.metrolist.android.viewmodels

import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.db.entities.PlaylistSongMap
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.setResourceReaderAndroidContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [33])
@OptIn(ExperimentalCoroutinesApi::class, ExperimentalResourceApi::class)
class PlaylistReorderTest {
    @Before
    fun initializeResources() {
        setResourceReaderAndroidContext(RuntimeEnvironment.getApplication())
        checkNotNull(
            javaClass.classLoader?.getResource("composeResources/com.metrolist.shared.generated.resources/values/strings.commonMain.cvr"),
        )
    }

    @Test
    fun overlappingCommitsKeepBothRemoteMovesAndLocalOrder() =
        runBlocking {
            Settings.replaceSharedForTest(Settings(MapSettings()))
            Dispatchers.setMain(Dispatchers.Unconfined)
            val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), MusicDatabase::class.java).build()
            val store = ViewModelStore()
            try {
                val playlist = PlaylistEntity(id = "LPtest", name = "Test", isLocal = true)
                db.dao().insert(playlist)
                listOf("a", "b", "c", "d").forEachIndexed { index, id ->
                    db.dao().insert(SongEntity(id = id, title = id))
                    db.dao().insert(
                        PlaylistSongMap(id = index + 1, playlistId = playlist.id, songId = id, position = index, setVideoId = "set-$id"),
                    )
                }
                val lookupStarted = CompletableDeferred<Unit>()
                val releaseLookup = CompletableDeferred<Unit>()
                val calls = mutableListOf<Pair<String, String?>>()
                val model =
                    PlaylistViewModel(
                        playlistId = playlist.id,
                        database = db,
                        findLocalPlaylist = { id ->
                            lookupStarted.complete(Unit)
                            releaseLookup.await()
                            db.dao().playlist(id).first()
                        },
                        moveRemoteSong = { id, song, successor ->
                            assertEquals("remote", id)
                            calls += song to successor
                            Result.success(Unit)
                        },
                    )
                store.put("playlist", model)
                awaitCondition { model.songs.value.size == 4 }
                db.dao().update(playlist.copy(browseId = "remote"))

                model.moveSong(0, 2)
                model.commitPendingReorder()
                withTimeout(10_000) { lookupStarted.await() }
                model.moveSong(3, 0)
                model.commitPendingReorder()
                assertEquals(listOf("d", "b", "c", "a"), model.songs.value.map { it.id })
                releaseLookup.complete(Unit)

                val final =
                    withTimeout(10_000) {
                        db.dao().playlistSongs(playlist.id).first { songs -> songs.map { it.song.id } == listOf("d", "b", "c", "a") }
                    }
                assertEquals(listOf("set-a" to "set-d", "set-d" to "set-b"), calls)
                assertEquals(listOf(0, 1, 2, 3), final.map { it.map.position })
            } finally {
                store.clear()
                db.close()
                Dispatchers.resetMain()
                Settings.replaceSharedForTest(null)
            }
        }

    @Test
    fun rejectedRemoteMoveDoesNotChangeCachedMembershipPositions() =
        runBlocking {
            Settings.replaceSharedForTest(Settings(MapSettings()))
            Dispatchers.setMain(Dispatchers.Unconfined)
            val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), MusicDatabase::class.java).build()
            val store = ViewModelStore()
            try {
                val playlist = PlaylistEntity(id = "LPtest", name = "Test", isLocal = true)
                db.dao().insert(playlist)
                listOf("a", "b").forEachIndexed { index, id ->
                    db.dao().insert(SongEntity(id = id, title = id))
                    db.dao().insert(
                        PlaylistSongMap(id = index + 1, playlistId = playlist.id, songId = id, position = index, setVideoId = "set-$id"),
                    )
                }
                val attempted = CompletableDeferred<Unit>()
                val model =
                    PlaylistViewModel(
                        playlistId = playlist.id,
                        database = db,
                        findLocalPlaylist = { id ->
                            db
                                .dao()
                                .playlist(id)
                                .first()
                                ?.let { it.copy(playlist = it.playlist.copy(browseId = "remote")) }
                        },
                        moveRemoteSong = { _, _, _ ->
                            attempted.complete(Unit)
                            Result.failure(IllegalStateException("offline"))
                        },
                    )
                store.put("playlist", model)
                awaitCondition { model.songs.value.size == 2 }
                model.moveSong(0, 1)
                model.commitPendingReorder()
                withTimeout(10_000) { attempted.await() }
                awaitCondition { model.operationState.value.message != null }
                assertEquals(
                    listOf("a", "b"),
                    db
                        .dao()
                        .playlistSongs(playlist.id)
                        .first()
                        .map { it.song.id },
                )
                assertTrue(model.operationState.value.message != null)
            } finally {
                store.clear()
                db.close()
                Dispatchers.resetMain()
                Settings.replaceSharedForTest(null)
            }
        }

    private suspend fun awaitCondition(condition: () -> Boolean) {
        withTimeout(10_000) {
            while (!condition()) delay(10)
        }
    }
}
