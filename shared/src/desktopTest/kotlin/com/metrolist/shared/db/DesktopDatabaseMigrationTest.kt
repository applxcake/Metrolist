package com.metrolist.shared.db

import androidx.sqlite.execSQL
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopDatabaseMigrationTest {
    @Test
    fun reportedSchemasUpgradeThroughRoomWithoutLosingLibraryData() =
        runBlocking {
            val directory = createTempDirectory("database-migration").toFile()
            try {
                listOf(47, 52, 55, 56, 57).forEach { version ->
                    val file = File(directory, "library-$version.db")
                    createLibrary(file, version)
                    val database = getDesktopDatabaseBuilder(file).build()
                    try {
                        assertEquals(
                            "Keep my music",
                            database
                                .dao()
                                .song("song")
                                .first()
                                ?.song
                                ?.title,
                        )
                        assertEquals(
                            listOf("song"),
                            database
                                .dao()
                                .playlistSongs("playlist")
                                .first()
                                .map { it.song.id },
                        )
                        assertEquals(1, database.dao().eventCount().first())
                        assertTrue(database.pendingScrobbleDao().all().isEmpty())
                        val cached = requireNotNull(database.dao().cachedLyrics("song"))
                        assertEquals("[00:01]Saved source", cached.lyrics)
                        assertEquals("SimpMusic", cached.provider)
                        assertEquals(425, cached.offsetMs)
                        assertEquals("Saved translation", cached.translatedLyrics)
                        assertFalse(cached.isUserSelected)
                        assertTrue(requireNotNull(database.dao().cachedLyrics("local")).isUserSelected)
                    } finally {
                        database.close()
                    }
                    JdbcSQLiteDriver().open(file.absolutePath).use { connection ->
                        connection.prepare("PRAGMA user_version").use {
                            assertTrue(it.step())
                            assertEquals(DATABASE_VERSION.toLong(), it.getLong(0))
                        }
                        connection.prepare("PRAGMA foreign_key_check").use { assertFalse(it.step()) }
                    }
                }
            } finally {
                directory.deleteRecursively()
            }
        }

    @Test
    fun unknownMigrationPathIsRejectedWithoutDeletingLibraryData() =
        runBlocking {
            val directory = createTempDirectory("database-unknown-version").toFile()
            val file = File(directory, "library.db")
            try {
                createLibrary(file, 47)
                JdbcSQLiteDriver().open(file.absolutePath).use { it.execSQL("PRAGMA user_version = 35") }
                val database = getDesktopDatabaseBuilder(file).build()
                try {
                    val error = assertFailsWith<IllegalStateException> { database.dao().historyRows() }
                    assertTrue(error.message.orEmpty().contains("A migration from 35 to $DATABASE_VERSION was required but not found"))
                } finally {
                    database.close()
                }
                JdbcSQLiteDriver().open(file.absolutePath).use { connection ->
                    connection.prepare("PRAGMA user_version").use {
                        assertTrue(it.step())
                        assertEquals(35L, it.getLong(0))
                    }
                    connection.prepare("SELECT title FROM song WHERE id = 'song'").use {
                        assertTrue(it.step())
                        assertEquals("Keep my music", it.getText(0))
                    }
                    connection.prepare("SELECT songId FROM playlist_song_map WHERE playlistId = 'playlist'").use {
                        assertTrue(it.step())
                        assertEquals("song", it.getText(0))
                    }
                    connection.prepare("SELECT playTime FROM event WHERE id = 1").use {
                        assertTrue(it.step())
                        assertEquals(30_000L, it.getLong(0))
                    }
                }
            } finally {
                directory.deleteRecursively()
            }
        }

    private fun createLibrary(
        file: File,
        version: Int,
    ) {
        val schemaPath =
            sequenceOf(Path.of("schemas"), Path.of("shared/schemas"))
                .map { it.resolve("com.metrolist.shared.db.MusicDatabase/$version.json") }
                .first { Files.exists(it) }
        val schema =
            Json
                .parseToJsonElement(Files.readString(schemaPath))
                .jsonObject
                .getValue("database")
                .jsonObject
        JdbcSQLiteDriver().open(file.absolutePath).use { connection ->
            schema.getValue("entities").jsonArray.forEach { entity ->
                val table = entity.jsonObject
                val name = table.getValue("tableName").jsonPrimitive.content
                connection.execSQL(
                    table
                        .getValue("createSql")
                        .jsonPrimitive.content
                        .replace("\${TABLE_NAME}", name),
                )
                table["indices"]?.jsonArray?.forEach { index ->
                    connection.execSQL(
                        index.jsonObject
                            .getValue("createSql")
                            .jsonPrimitive.content
                            .replace("\${TABLE_NAME}", name),
                    )
                }
            }
            schema.getValue("views").jsonArray.forEach { view ->
                val name =
                    view.jsonObject
                        .getValue("viewName")
                        .jsonPrimitive.content
                connection.execSQL(
                    view.jsonObject
                        .getValue("createSql")
                        .jsonPrimitive.content
                        .replace("\${VIEW_NAME}", name),
                )
            }
            schema.getValue("setupQueries").jsonArray.forEach { connection.execSQL(it.jsonPrimitive.content) }
            connection.execSQL("PRAGMA user_version = $version")
            connection.execSQL("PRAGMA foreign_keys = ON")
            connection.execSQL(
                "INSERT INTO song (id, title, duration, liked, totalPlayTime) VALUES ('song', 'Keep my music', 240, 1, 30000)",
            )
            connection.execSQL("INSERT INTO playlist (id, name) VALUES ('playlist', 'Keep my playlist')")
            connection.execSQL("INSERT INTO playlist_song_map (playlistId, songId, position) VALUES ('playlist', 'song', 0)")
            connection.execSQL("INSERT INTO event (id, songId, timestamp, playTime) VALUES (1, 'song', 1000, 30000)")
            connection.execSQL(
                "INSERT INTO lyrics (id, lyrics, provider, offsetMs, translatedLyrics) " +
                    "VALUES ('song', '[00:01]Saved source', 'SimpMusic', 425, 'Saved translation')",
            )
            connection.execSQL("INSERT INTO lyrics (id, lyrics, provider) VALUES ('local', 'My edit', 'METROLIST_LOCAL')")
            if (version >= 57) connection.execSQL("UPDATE lyrics SET isUserSelected = 1 WHERE id = 'local'")
        }
    }
}
