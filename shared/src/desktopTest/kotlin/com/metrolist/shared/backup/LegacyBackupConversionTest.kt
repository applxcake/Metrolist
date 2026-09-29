package com.metrolist.shared.backup

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import com.metrolist.shared.db.JdbcSQLiteDriver
import com.metrolist.shared.db.getDatabaseBuilder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails

class LegacyBackupConversionTest {
    @Test
    fun failedConversionRollsBackAndDetachesTheLegacyDatabase() {
        val directory = Files.createTempDirectory("legacy-conversion").toFile()
        try {
            val current = directory.resolve("current.db")
            val legacy = directory.resolve("legacy.db")
            val database = getDatabaseBuilder(current).build()
            try {
                runBlocking { database.dao().eventCount().first() }
            } finally {
                database.close()
            }
            JdbcSQLiteDriver().open(legacy.absolutePath).use { connection ->
                listOf(
                    "CREATE TABLE song (id TEXT PRIMARY KEY)",
                    "CREATE TABLE artist (id INTEGER PRIMARY KEY, name TEXT)",
                    "CREATE TABLE playlist (playlistId INTEGER PRIMARY KEY, name TEXT)",
                    "CREATE TABLE playlist_song (id INTEGER PRIMARY KEY, playlistId INTEGER, songId TEXT, idInPlaylist INTEGER)",
                ).forEach(connection::execSQL)
            }

            JdbcSQLiteDriver().open(current.absolutePath).use { connection ->
                connection.execSQL("INSERT INTO search_history (query) VALUES ('kept')")

                assertFails { copyLegacyBackupTables(connection, legacy.absolutePath, legacyVersion = 1) }

                assertEquals(listOf("kept"), connection.texts("SELECT query FROM search_history"))
                assertEquals(listOf("main"), connection.texts("SELECT name FROM pragma_database_list"))
            }
        } finally {
            directory.deleteRecursively()
        }
    }

    private fun SQLiteConnection.texts(sql: String): List<String> =
        prepare(sql).use { statement -> buildList { while (statement.step()) add(statement.getText(0)) } }
}
