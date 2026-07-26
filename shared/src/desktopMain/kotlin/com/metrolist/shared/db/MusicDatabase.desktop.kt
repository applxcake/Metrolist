package com.metrolist.shared.db

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import com.metrolist.shared.utils.XdgUtils
import kotlinx.coroutines.Dispatchers
import java.io.File

val MIGRATION_45_46 =
    object : Migration(45, 46) {
        override fun migrate(connection: SQLiteConnection) {
            connection.execSQL(REMOVE_CORRUPTED_LOCAL_PLAYLISTS_SQL)
        }
    }

val MIGRATION_44_45 =
    object : Migration(44, 45) {
        override fun migrate(connection: SQLiteConnection) {
            connection.execSQL("ALTER TABLE lyrics ADD COLUMN offsetMs INTEGER NOT NULL DEFAULT 0")
            connection.execSQL(
                """
                UPDATE lyrics
                SET offsetMs = COALESCE(
                    (SELECT lyricsOffset FROM song WHERE song.id = lyrics.id),
                    0
                )
                """.trimIndent(),
            )
            connection.execSQL("UPDATE speed_dial SET type = 'PODCAST' WHERE type = 'PLAYLIST' AND id LIKE 'MPSP%'")
        }
    }

val MIGRATION_39_40 =
    object : Migration(39, 40) {
        override fun migrate(connection: SQLiteConnection) {
            connection.execSQL(
                """
                CREATE TABLE IF NOT EXISTS cached_audio (
                    songId TEXT NOT NULL PRIMARY KEY,
                    title TEXT NOT NULL,
                    artist TEXT NOT NULL,
                    album TEXT,
                    thumbnailUrl TEXT,
                    filePath TEXT NOT NULL,
                    mimeType TEXT,
                    fileSize INTEGER NOT NULL,
                    cachedAt INTEGER NOT NULL,
                    lastAccessedAt INTEGER NOT NULL,
                    cacheLocation TEXT NOT NULL,
                    kind TEXT NOT NULL DEFAULT 'CACHE'
                )
                """.trimIndent(),
            )
        }
    }

val MIGRATION_40_41 =
    object : Migration(40, 41) {
        override fun migrate(connection: SQLiteConnection) {
            connection.execSQL("ALTER TABLE cached_audio ADD COLUMN kind TEXT NOT NULL DEFAULT 'CACHE'")
        }
    }

val MIGRATION_41_42 =
    object : Migration(41, 42) {
        override fun migrate(connection: SQLiteConnection) {
            connection.execSQL("ALTER TABLE event ADD COLUMN source TEXT NOT NULL DEFAULT 'LOCAL'")
            connection.execSQL("ALTER TABLE event ADD COLUMN remoteFeedbackToken TEXT")
            connection.execSQL("ALTER TABLE event ADD COLUMN remoteSynced INTEGER NOT NULL DEFAULT false")
            connection.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_event_remoteFeedbackToken ON event(remoteFeedbackToken)")
        }
    }

val MIGRATION_42_43 =
    object : Migration(42, 43) {
        override fun migrate(connection: SQLiteConnection) {
            connection.execSQL("ALTER TABLE lyrics ADD COLUMN translationSourceHash TEXT NOT NULL DEFAULT ''")
            connection.execSQL("ALTER TABLE lyrics ADD COLUMN translationConfigKey TEXT NOT NULL DEFAULT ''")
            connection.execSQL("ALTER TABLE lyrics ADD COLUMN translationNotNeeded INTEGER NOT NULL DEFAULT false")
        }
    }

val MIGRATION_43_44 =
    object : Migration(43, 44) {
        override fun migrate(connection: SQLiteConnection) {
            connection.execSQL("ALTER TABLE playlist ADD COLUMN description TEXT")
        }
    }

val MIGRATION_38_39 =
    object : Migration(38, 39) {
        override fun migrate(connection: SQLiteConnection) {
            // Desktop uses a separate database file; no legacy standalone data to migrate
        }
    }

val MIGRATION_37_38 =
    object : Migration(37, 38) {
        override fun migrate(connection: SQLiteConnection) {
            // No schema changes between 37 and 38; version bump only
        }
    }

val MIGRATION_36_37 =
    object : Migration(36, 37) {
        override fun migrate(connection: SQLiteConnection) {
            // No migration needed, since desktop doesn't have the older schema lmao
        }
    }

actual fun getDatabaseBuilder(context: Any?): RoomDatabase.Builder<MusicDatabase> {
    val dbFile = File(XdgUtils.getXdgDataHome(), "metrolist/metrolist.db")
    dbFile.parentFile.mkdirs() // Ensure the directory exists
    return getDesktopDatabaseBuilder(dbFile)
}

internal fun getDesktopDatabaseBuilder(dbFile: File): RoomDatabase.Builder<MusicDatabase> =
    Room
        .databaseBuilder<MusicDatabase>(
            name = dbFile.absolutePath,
        ).setDriver(JdbcSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .addMigrations(
            MIGRATION_36_37,
            MIGRATION_37_38,
            MIGRATION_38_39,
            MIGRATION_39_40,
            MIGRATION_40_41,
            MIGRATION_41_42,
            MIGRATION_42_43,
            MIGRATION_43_44,
            MIGRATION_44_45,
            MIGRATION_45_46,
        )
