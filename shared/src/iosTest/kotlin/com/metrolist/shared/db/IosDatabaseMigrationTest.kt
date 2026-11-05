@file:OptIn(ExperimentalForeignApi::class)

package com.metrolist.shared.db

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.metrolist.shared.db.entities.HistoryProvenance
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.db.entities.PlaylistSongMap
import com.metrolist.shared.model.SongItem
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.Path.Companion.toPath
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IosDatabaseMigrationTest {
    @Test
    fun unreadableVersionDoesNotBlockRoomOrChangeTheFile() {
        val path = "${NSTemporaryDirectory()}corrupt-${NSUUID().UUIDString}.db"
        try {
            val bytes = "unreadable legacy database".encodeToByteArray()
            FileSystem.SYSTEM.write(path.toPath()) { write(bytes) }
            getIosDatabaseBuilder(path)
            assertContentEquals(bytes, FileSystem.SYSTEM.read(path.toPath()) { readByteArray() })
        } finally {
            NSFileManager.defaultManager.removeItemAtPath(path, error = null)
        }
    }

    @Test
    fun supportedVersionsAndMissingFilesReachRoomUnchanged() {
        val path = "${NSTemporaryDirectory()}supported-${NSUUID().UUIDString}.db"
        try {
            getIosDatabaseBuilder(path)
            assertFalse(FileSystem.SYSTEM.exists(path.toPath()))
            listOf(0, DATABASE_VERSION - 1, DATABASE_VERSION).forEach { version ->
                BundledSQLiteDriver().open(path).use { it.execSQL("PRAGMA user_version = $version") }
                val before = FileSystem.SYSTEM.read(path.toPath()) { readByteArray() }
                getIosDatabaseBuilder(path)
                assertContentEquals(before, FileSystem.SYSTEM.read(path.toPath()) { readByteArray() })
            }
        } finally {
            NSFileManager.defaultManager.removeItemAtPath(path, error = null)
        }
    }

    @Test
    fun newerSchemaIsRejectedWithoutChangingTheFile() {
        val path = "${NSTemporaryDirectory()}downgrade-${NSUUID().UUIDString}.db"
        try {
            BundledSQLiteDriver().open(path).use {
                it.execSQL("CREATE TABLE library (title TEXT)")
                it.execSQL("INSERT INTO library VALUES ('Keep my music')")
                it.execSQL("PRAGMA user_version = ${DATABASE_VERSION + 1}")
            }
            val before = FileSystem.SYSTEM.read(path.toPath()) { readByteArray() }
            val error = assertFailsWith<DatabaseDowngradeException> { getIosDatabaseBuilder(path) }
            assertEquals(DATABASE_VERSION + 1, error.databaseVersion)
            assertContentEquals(before, FileSystem.SYSTEM.read(path.toPath()) { readByteArray() })
        } finally {
            NSFileManager.defaultManager.removeItemAtPath(path, error = null)
        }
    }

    @Test
    fun version55OnDiskLibraryRetainsHistoryAndPlaylistMembership() =
        runTest {
            val path = "${NSTemporaryDirectory()}migration-${NSUUID().UUIDString}.db"
            try {
                val original = getIosDatabaseBuilder(path).build()
                try {
                    val event =
                        requireNotNull(original.recordHistoryPlay(SongItem("song", "Song", null, emptyList(), null), 1000, playTimeMs = 10))
                    original.dao().insert(HistoryProvenance("legacy", 7, "song", 1000, null, event))
                    original.dao().upsert(PlaylistEntity(id = "local", name = "Playlist", browseId = "remote"))
                    original.dao().insert(PlaylistSongMap(playlistId = "local", songId = "song", position = 0))
                } finally {
                    original.close()
                }
                BundledSQLiteDriver().open(path).use { connection ->
                    connection.execSQL("DROP INDEX index_event_songId_timestamp_remoteOrder_id")
                    connection.execSQL("ALTER TABLE song DROP COLUMN isUnavailable")
                    connection.execSQL("ALTER TABLE event DROP COLUMN remoteAccountKey")
                    connection.execSQL("ALTER TABLE event DROP COLUMN remoteDateLabel")
                    connection.execSQL("ALTER TABLE event DROP COLUMN remoteOrder")
                    connection.execSQL("ALTER TABLE lyrics DROP COLUMN isUserSelected")
                    connection.execSQL("ALTER TABLE lyrics DROP COLUMN missLookupKey")
                    connection.execSQL("ALTER TABLE lyrics DROP COLUMN missExpiresAt")
                    connection.execSQL("DROP TABLE pending_scrobble")
                    // Version 56 only adds these indexes; removing them reconstructs the version 55 schema.
                    connection.execSQL("DROP INDEX index_playlist_browseId")
                    connection.execSQL("DROP INDEX index_history_provenance_legacyId_songId")
                    connection.execSQL("DELETE FROM room_master_table")
                    connection.execSQL("PRAGMA user_version = 55")
                }
                val upgraded = getIosDatabaseBuilder(path).build()
                try {
                    assertEquals(1, upgraded.dao().eventCount().first())
                    assertEquals("local", upgraded.dao().findPlaylistEntity("remote")?.id)
                    assertEquals(
                        listOf("song"),
                        upgraded
                            .dao()
                            .playlistSongs("local")
                            .first()
                            .map { it.song.id },
                    )
                } finally {
                    upgraded.close()
                }
                BundledSQLiteDriver().open(path).use { connection ->
                    connection.prepare("PRAGMA user_version").use {
                        assertTrue(it.step())
                        assertEquals(DATABASE_VERSION.toLong(), it.getLong(0))
                    }
                    connection
                        .prepare(
                            "SELECT count(*) FROM sqlite_master WHERE name IN ('index_playlist_browseId', 'index_history_provenance_legacyId_songId')",
                        ).use {
                            assertTrue(it.step())
                            assertEquals(2L, it.getLong(0))
                        }
                }
            } finally {
                listOf(path, "$path-wal", "$path-shm").forEach { NSFileManager.defaultManager.removeItemAtPath(it, error = null) }
            }
        }
}
