package com.metrolist.shared.db

import androidx.sqlite.execSQL
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class DesktopDatabaseVersionTest {
    @Test
    fun newerDatabaseIsRejectedBeforeRoomOpensItAndRemainsUnchanged() {
        val directory = createTempDirectory("database-version").toFile()
        try {
            val file = File(directory, "library.db")
            JdbcSQLiteDriver().open(file.absolutePath).use { connection ->
                connection.execSQL("CREATE TABLE library (title TEXT)")
                connection.execSQL("INSERT INTO library VALUES ('Keep my music')")
                connection.execSQL("PRAGMA user_version = ${DATABASE_VERSION + 1}")
            }
            val original = file.readBytes()
            val error = assertFailsWith<DesktopDatabaseVersionException> { getDesktopDatabaseBuilder(file) }
            assertEquals(DATABASE_VERSION + 1, error.databaseVersion)
            assertEquals(DATABASE_VERSION, error.supportedVersion)
            assertContentEquals(original, file.readBytes())
            JdbcSQLiteDriver().open(file.absolutePath).use { connection ->
                connection.prepare("SELECT title FROM library").use {
                    it.step()
                    assertEquals("Keep my music", it.getText(0))
                }
            }
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun existingSupportedVersionsAndNewInstallsStillReachRoom() {
        val directory = createTempDirectory("database-version").toFile()
        try {
            val file = File(directory, "library.db")
            getDesktopDatabaseBuilder(file)
            assertFalse(file.exists())
            listOf(0, 46, 49, DATABASE_VERSION).forEach { version ->
                JdbcSQLiteDriver().open(file.absolutePath).use { it.execSQL("PRAGMA user_version = $version") }
                getDesktopDatabaseBuilder(file)
            }
        } finally {
            directory.deleteRecursively()
        }
    }
}
