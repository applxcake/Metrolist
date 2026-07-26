package com.metrolist.shared.db

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class PlaylistMigrationTest {
    @Test
    fun migrationRemovesOnlyCorruptedLocalPlaylistPlaceholders() {
        val path = Files.createTempFile("metrolist-playlist-migration", ".db")
        try {
            val connection = JdbcSQLiteDriver().open(path.toString())
            connection
                .prepare(
                    """
                    CREATE TABLE playlist (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        browseId TEXT,
                        isEditable INTEGER NOT NULL,
                        isLocal INTEGER NOT NULL,
                        remoteSongCount INTEGER,
                        thumbnailUrl TEXT
                    )
                    """.trimIndent(),
                ).use { assertFalse(it.step()) }
            connection
                .prepare(
                    """
                    CREATE TABLE playlist_song_map (
                        id INTEGER PRIMARY KEY,
                        playlistId TEXT NOT NULL
                    )
                    """.trimIndent(),
                ).use { assertFalse(it.step()) }
            connection
                .prepare(
                    """
                    INSERT INTO playlist(id, name, browseId, isEditable, isLocal, remoteSongCount, thumbnailUrl)
                    VALUES
                        ('LPdead0001', 'Playlist', NULL, 0, 0, 0, NULL),
                        ('LPvalid001', 'Playlist', NULL, 1, 0, NULL, NULL),
                        ('LPsongs001', 'Playlist', NULL, 0, 0, 0, NULL),
                        ('VLremote01', 'Playlist', NULL, 0, 0, 0, NULL)
                    """.trimIndent(),
                ).use { assertFalse(it.step()) }
            connection
                .prepare(
                    "INSERT INTO playlist_song_map(id, playlistId) VALUES (1, 'LPsongs001')",
                ).use { assertFalse(it.step()) }

            MIGRATION_45_46.migrate(connection)

            val remainingIds = mutableListOf<String>()
            connection.prepare("SELECT id FROM playlist ORDER BY id").use { statement ->
                while (statement.step()) remainingIds += statement.getText(0)
            }
            assertEquals(listOf("LPsongs001", "LPvalid001", "VLremote01"), remainingIds)
            connection.close()
        } finally {
            Files.deleteIfExists(path)
        }
    }
}
