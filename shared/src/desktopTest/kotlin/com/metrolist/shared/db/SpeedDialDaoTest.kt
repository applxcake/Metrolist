package com.metrolist.shared.db

import com.metrolist.shared.db.entities.SpeedDialItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.artworkExplicitness
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds

class SpeedDialDaoTest {
    @Test
    fun libraryArtworkAndFreshPinsAvoidBrowsesUntilExpiry() =
        withDatabase { database ->
            val dao = database.speedDialDao()
            dao.pin(SpeedDialItem("VLknown", title = "Known", type = "PLAYLIST", thumbnailUrl = "old.jpg"))
            dao.pin(SpeedDialItem("unknown", title = "Unknown", type = "PLAYLIST", thumbnailUrl = "saved.jpg"))
            val refreshed = mutableMapOf("unknown" to 1_000L)
            val calls = mutableListOf<String>()
            val load: suspend (String) -> PlaylistItem? = { id ->
                calls += id
                PlaylistItem(id, id, "fresh.jpg")
            }
            database.refreshSpeedDialArtwork(mapOf("known" to "library.jpg"), refreshed, 2_000, load)
            assertEquals(emptyList(), calls)
            assertEquals("library.jpg", dao.getAllOnce().first { it.id == "VLknown" }.thumbnailUrl)
            database.refreshSpeedDialArtwork(mapOf("known" to "library.jpg"), refreshed, 86_402_000, load)
            assertEquals(listOf("unknown"), calls)
            database.refreshSpeedDialArtwork(emptyMap(), refreshed, 86_403_000, load)
            assertEquals(listOf("unknown"), calls)
        }

    @Test
    fun refreshRepairsMissingAndExpiredArtworkWithoutChangingPins() =
        withDatabase { database ->
            val dao = database.speedDialDao()
            val pins =
                listOf(
                    SpeedDialItem("missing", title = "Missing", type = "PLAYLIST"),
                    SpeedDialItem("expired", title = "Expired", type = "PLAYLIST", thumbnailUrl = "expired.jpg"),
                    SpeedDialItem("offline", title = "Offline", type = "PLAYLIST", thumbnailUrl = "saved.jpg"),
                    SpeedDialItem("removed", title = "Removed", type = "PLAYLIST"),
                    SpeedDialItem("local", title = "Local", type = "LOCAL_PLAYLIST"),
                )
            pins.forEach { dao.pin(it) }
            val before = dao.getAllOnce()
            val requested = mutableListOf<String>()
            database.refreshSpeedDialArtwork { id ->
                requested += id
                when (id) {
                    "local" -> {
                        error("Local playlists must not be fetched")
                    }

                    "offline" -> {
                        error("Offline")
                    }

                    "removed" -> {
                        dao.unpin(id)
                        PlaylistItem(id, id, "removed.jpg")
                    }

                    else -> {
                        PlaylistItem(id, id, "$id-fresh.jpg")
                    }
                }
            }
            val restored = dao.getAllOnce()
            assertEquals(listOf("missing", "expired", "offline", "removed"), requested)
            assertEquals(listOf("missing", "expired", "offline", "local"), restored.map { it.id })
            assertEquals(listOf("missing-fresh.jpg", "expired-fresh.jpg", "saved.jpg", null), restored.map { it.thumbnailUrl })
            assertEquals(before.take(3).map { it.createDate }, restored.take(3).map { it.createDate })
            assertEquals("missing-fresh.jpg", (restored.first().toYTItem() as PlaylistItem).thumbnail)
        }

    @Test
    fun mutationsKeepAContiguousDeterministicOrder() =
        withDatabase { database ->
            val dao = database.speedDialDao()
            dao.pin(item("a", "A"))
            dao.pin(item("b", "B"))
            dao.pin(item("c", "C"))
            dao.moveEarlier("c")
            assertOrder(dao.getAllOnce(), "a", "c", "b")

            dao.moveLater("a")
            assertOrder(dao.getAllOnce(), "c", "a", "b")

            dao.unpin("a")
            assertOrder(dao.getAllOnce(), "c", "b")

            dao.pin(item("c", "Updated"))
            assertOrder(dao.getAllOnce(), "c", "b")
            assertEquals("Updated", dao.getAllOnce().first().title)

            dao.deleteAll()
            assertEquals(emptyList(), dao.getAllOnce())
        }

    @Test
    fun localPlaylistRoundTripPreservesLocalStatus() {
        val stored =
            SpeedDialItem.fromYTItem(
                PlaylistItem(id = "42", title = "Restored local", thumbnail = null, isLocal = true),
            )

        assertEquals("LOCAL_PLAYLIST", stored.type)
        assertEquals(true, (stored.toYTItem() as PlaylistItem).isLocal)
    }

    @Test
    fun songRoundTripPreservesKnownAndUnknownExplicitness() =
        withDatabase { database ->
            val songs =
                listOf(
                    SongItem("explicit", "Explicit", null, emptyList(), null, isExplicit = true, explicitness = true),
                    SongItem("clean", "Clean", null, emptyList(), null, explicitness = false),
                    SongItem("unknown", "Unknown", null, emptyList(), null),
                )
            songs.forEach { database.speedDialDao().pin(SpeedDialItem.fromYTItem(it)) }
            val restored = database.speedDialDao().getAllOnce().associate { it.id to (it.toYTItem() as SongItem).artworkExplicitness }

            assertEquals(setOf("explicit", "clean", "unknown"), restored.keys)
            assertEquals(true, restored["explicit"])
            assertEquals(false, restored["clean"])
            assertEquals(null, restored["unknown"])
        }

    @Test
    fun flowEmitsAfterPin() =
        withDatabase { database ->
            val dao = database.speedDialDao()
            val emission =
                async {
                    withTimeout(5_000.milliseconds) { dao.getAll().first { rows -> rows.map { it.id } == listOf("a") } }
                }

            dao.pin(item("a", "A"))

            assertEquals(listOf("a"), emission.await().map { it.id })
        }

    @Test
    fun pinNormalizesDuplicateLegacyIndexesInDeterministicOrder() =
        withDatabase { database ->
            val dao = database.speedDialDao()
            dao.insert(item("b", "B").copy(index = 0, createDate = 2))
            dao.insert(item("a", "A").copy(index = 0, createDate = 1))

            dao.pin(item("c", "C"))

            assertOrder(dao.getAllOnce(), "a", "b", "c")
        }

    @Test
    fun pinRejectsItemsBeyondVisibleCapacity() =
        withDatabase { database ->
            val dao = database.speedDialDao()
            repeat(28) { index -> dao.pin(item(index.toString().padStart(2, '0'), "Item $index")) }

            assertEquals(27, dao.getAllOnce().size)
        }

    private fun assertOrder(
        items: List<SpeedDialItem>,
        vararg ids: String,
    ) {
        assertEquals(ids.toList(), items.map { it.id })
        assertEquals(items.indices.toList(), items.map { it.index })
    }

    private fun item(
        id: String,
        title: String,
    ) = SpeedDialItem(id = id, title = title, type = "SONG", createDate = id.first().code.toLong())

    private fun withDatabase(block: suspend kotlinx.coroutines.CoroutineScope.(MusicDatabase) -> Unit) =
        runBlocking {
            val path = Files.createTempFile("metrolist-speed-dial", ".db")
            Files.deleteIfExists(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            try {
                block(database)
            } finally {
                database.close()
                Files.deleteIfExists(path)
            }
        }
}
