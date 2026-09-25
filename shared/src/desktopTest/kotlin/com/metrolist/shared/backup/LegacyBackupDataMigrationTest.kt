package com.metrolist.shared.backup

import com.metrolist.shared.db.DATABASE_VERSION
import com.metrolist.shared.db.JdbcSQLiteDriver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LegacyBackupDataMigrationTest {
    @Test
    fun appliesTheApplicableRoomDataMigrationsForEverySupportedVersion() {
        (listOf(1) + (36..DATABASE_VERSION)).forEach { version ->
            val connection = JdbcSQLiteDriver().open(":memory:")
            try {
                listOf(
                    "CREATE TABLE song (id TEXT PRIMARY KEY, lyricsOffset INTEGER NOT NULL DEFAULT 0)",
                    "CREATE TABLE lyrics (id TEXT PRIMARY KEY, offsetMs INTEGER NOT NULL DEFAULT 0)",
                    "CREATE TABLE speed_dial (id TEXT PRIMARY KEY, type TEXT NOT NULL)",
                    "CREATE TABLE playlist (id TEXT PRIMARY KEY, name TEXT NOT NULL, browseId TEXT, isEditable INTEGER NOT NULL, isLocal INTEGER NOT NULL, remoteSongCount INTEGER NOT NULL, thumbnailUrl TEXT)",
                    "CREATE TABLE playlist_song_map (playlistId TEXT NOT NULL)",
                    "INSERT INTO song VALUES ('song', 425)",
                    "INSERT INTO lyrics VALUES ('song', ${if (version < 45) 0 else 425})",
                    "INSERT INTO speed_dial VALUES ('MPSPpodcast', '${if (version < 45) "PLAYLIST" else "PODCAST"}')",
                    "INSERT INTO playlist VALUES ('LP12345678', 'Playlist', NULL, 0, 0, 0, NULL)",
                ).forEach { sql -> connection.prepare(sql).use { it.step() } }

                legacyBackupDataMigrations(version).forEach { sql -> connection.prepare(sql).use { it.step() } }

                connection.prepare("SELECT offsetMs FROM lyrics WHERE id = 'song'").use {
                    assertEquals(true, it.step())
                    assertEquals(425L, it.getLong(0), "lyrics offset for version $version")
                }
                connection.prepare("SELECT type FROM speed_dial WHERE id = 'MPSPpodcast'").use {
                    assertEquals(true, it.step())
                    assertEquals("PODCAST", it.getText(0), "speed dial type for version $version")
                }
                connection.prepare("SELECT 1 FROM playlist WHERE id = 'LP12345678'").use {
                    assertEquals(version >= 46, it.step(), "placeholder playlist for version $version")
                }
            } finally {
                connection.close()
            }
        }
    }

    @Test
    fun requiresCompleteKnownTableSetsForSupportedSchemas() {
        val tables =
            setOf(
                "song",
                "artist",
                "album",
                "playlist",
                "song_artist_map",
                "song_album_map",
                "album_artist_map",
                "playlist_song_map",
                "search_history",
                "format",
                "lyrics",
                "event",
                "related_song_map",
                "set_video_id",
                "playCount",
                "recognition_history",
                "speed_dial",
                "podcast",
            )
        requireSupportedBackupDatabaseTables(36, tables)
        requireSupportedBackupDatabaseTables(38, (tables - "speed_dial") + "speed_dial_item")
        requireSupportedBackupDatabaseTables(39, tables)
        requireSupportedBackupDatabaseTables(40, tables + "cached_audio")
        requireSupportedBackupDatabaseTables(50, tables + "import_track_match")
        assertFailsWith<IllegalArgumentException> { requireSupportedBackupDatabaseTables(50, tables) }
        requireSupportedBackupDatabaseTables(1, setOf("song", "artist", "playlist", "playlist_song"))
        requireSupportedBackupDatabaseTables(
            1,
            setOf("song", "artist", "playlist", "playlist_song", "speed_dial_item", "download"),
        )
        assertFailsWith<IllegalArgumentException> {
            requireSupportedBackupDatabaseTables(38, tables + "speed_dial_item")
        }
        assertFailsWith<IllegalArgumentException> {
            requireSupportedBackupDatabaseTables(39, tables + "cached_audio")
        }
        assertFailsWith<IllegalArgumentException> {
            requireSupportedBackupDatabaseTables(40, (tables - "speed_dial") + "cached_audio" + "speed_dial_item")
        }
        assertFailsWith<IllegalArgumentException> { requireSupportedBackupDatabaseTables(44, tables - "lyrics") }
        assertFailsWith<IllegalArgumentException> { requireSupportedBackupDatabaseTables(49, tables + "unknown_data") }
    }

    @Test
    fun rejectsUnsupportedHistoricalSchemaVersions() {
        assertFailsWith<IllegalArgumentException> { legacyBackupDataMigrations(35) }
        assertFailsWith<IllegalArgumentException> { legacyBackupDataMigrations(DATABASE_VERSION + 1) }
    }
}
