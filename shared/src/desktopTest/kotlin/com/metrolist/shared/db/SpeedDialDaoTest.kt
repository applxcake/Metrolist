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

            dao.clearPinned()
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
