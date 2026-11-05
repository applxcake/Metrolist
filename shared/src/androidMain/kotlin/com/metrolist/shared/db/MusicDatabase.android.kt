/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_61_62 =
    object : Migration(61, 62) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_61_62_SQL.forEach { db.execSQL(it) }
        }
    }

val MIGRATION_60_61 =
    object : Migration(60, 61) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_60_61_SQL.forEach { db.execSQL(it) }
        }
    }

val MIGRATION_59_60 =
    object : Migration(59, 60) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_59_60_SQL.forEach { db.execSQL(it) }
        }
    }

val MIGRATION_58_59 =
    object : Migration(58, 59) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_58_59_SQL.forEach { db.execSQL(it) }
        }
    }

val MIGRATION_57_58 =
    object : Migration(57, 58) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_57_58_SQL.forEach { db.execSQL(it) }
        }
    }

val MIGRATION_45_46 =
    object : Migration(45, 46) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_45_46_SQL.forEach { db.execSQL(it) }
        }
    }

val MIGRATION_46_47 =
    object : Migration(46, 47) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_46_47_SQL.forEach { db.execSQL(it) }
        }
    }

val MIGRATION_47_48 =
    object : Migration(47, 48) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_47_48_SQL.forEach { db.execSQL(it) }
        }
    }

val MIGRATION_48_49 =
    object : Migration(48, 49) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_48_49_SQL.forEach { db.execSQL(it) }
        }
    }

val MIGRATION_51_52 =
    object : Migration(51, 52) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_51_52_SQL.forEach { db.execSQL(it) }
        }
    }

val MIGRATION_52_53 =
    object : Migration(52, 53) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_52_53_SQL.forEach { db.execSQL(it) }
        }
    }

val MIGRATION_56_57 =
    object : Migration(56, 57) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_56_57_SQL.forEach { db.execSQL(it) }
        }
    }

val MIGRATION_55_56 =
    object : Migration(55, 56) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_55_56_SQL.forEach { db.execSQL(it) }
        }
    }

val MIGRATION_54_55 =
    object : Migration(54, 55) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_54_55_SQL.forEach { db.execSQL(it) }
        }
    }

val MIGRATION_53_54 =
    object : Migration(53, 54) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_53_54_SQL.forEach { db.execSQL(it) }
        }
    }

val MIGRATION_50_51 =
    object : Migration(50, 51) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_50_51_SQL.forEach { db.execSQL(it) }
        }
    }

val MIGRATION_49_50 =
    object : Migration(49, 50) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_49_50_SQL.forEach { db.execSQL(it) }
        }
    }

val MIGRATION_44_45 =
    object : Migration(44, 45) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_44_45_SQL.forEach { db.execSQL(it) }
        }
    }

val MIGRATION_39_40 =
    object : Migration(39, 40) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_39_40_SQL.forEach { db.execSQL(it) }
        }
    }

val MIGRATION_40_41 =
    object : Migration(40, 41) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_40_41_SQL.forEach { db.execSQL(it) }
        }
    }

val MIGRATION_41_42 =
    object : Migration(41, 42) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_41_42_SQL.forEach { db.execSQL(it) }
        }
    }

val MIGRATION_42_43 =
    object : Migration(42, 43) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_42_43_SQL.forEach { db.execSQL(it) }
        }
    }

val MIGRATION_43_44 =
    object : Migration(43, 44) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_43_44_SQL.forEach { db.execSQL(it) }
        }
    }

val MIGRATION_38_39 =
    object : Migration(38, 39) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("PRAGMA foreign_keys = OFF")
            try {
                // 1. Handle speed_dial table: standalone uses `speed_dial_item` without `index`.
                //    KMP already renamed it to `speed_dial` and added `index` in 36→37.
                val hasOldTable =
                    db
                        .query("SELECT name FROM sqlite_master WHERE type='table' AND name='speed_dial_item'")
                        .use { it.moveToFirst() }
                if (hasOldTable) {
                    // Rename standalone table to KMP name and add missing `index` column
                    db.execSQL("ALTER TABLE speed_dial_item RENAME TO speed_dial")
                    var hasIndex = false
                    db.query("PRAGMA table_info(speed_dial)").use { c ->
                        val nameIdx = c.getColumnIndexOrThrow("name")
                        while (c.moveToNext()) {
                            if (c.getString(nameIdx) == "index") {
                                hasIndex = true
                                break
                            }
                        }
                    }
                    if (!hasIndex) {
                        db.execSQL("ALTER TABLE speed_dial ADD COLUMN `index` INTEGER NOT NULL DEFAULT 0")
                    }
                } else {
                    // KMP user: table already `speed_dial`; just ensure `index` is present
                    var hasIndex = false
                    db.query("PRAGMA table_info(speed_dial)").use { c ->
                        val nameIdx = c.getColumnIndexOrThrow("name")
                        while (c.moveToNext()) {
                            if (c.getString(nameIdx) == "index") {
                                hasIndex = true
                                break
                            }
                        }
                    }
                    if (!hasIndex) {
                        db.execSQL("ALTER TABLE speed_dial ADD COLUMN `index` INTEGER NOT NULL DEFAULT 0")
                    }
                }

                // Helper to read a column's default value literal
                fun columnDefaultIs(
                    table: String,
                    column: String,
                    expected: String,
                ): Boolean =
                    db
                        .query("PRAGMA table_info($table)")
                        .use { c ->
                            val nameIdx = c.getColumnIndexOrThrow("name")
                            val dfltIdx = c.getColumnIndexOrThrow("dflt_value")
                            var match = false
                            while (c.moveToNext()) {
                                if (c.getString(nameIdx) == column) {
                                    match = c.getString(dfltIdx) == expected
                                    break
                                }
                            }
                            match
                        }

                // 2. Normalize boolean defaults for older SQLite versions.
                if (!columnDefaultIs("song", "explicit", "0")) {
                    db.execSQL(
                        """
                        CREATE TABLE song_new (
                            id TEXT NOT NULL PRIMARY KEY,
                            title TEXT NOT NULL,
                            duration INTEGER NOT NULL,
                            thumbnailUrl TEXT,
                            albumId TEXT,
                            albumName TEXT,
                            explicit INTEGER NOT NULL DEFAULT 0,
                            year INTEGER,
                            date INTEGER,
                            dateModified INTEGER,
                            liked INTEGER NOT NULL,
                            likedDate INTEGER,
                            totalPlayTime INTEGER NOT NULL,
                            inLibrary INTEGER,
                            dateDownload INTEGER,
                            isLocal INTEGER NOT NULL DEFAULT 0,
                            libraryAddToken TEXT,
                            libraryRemoveToken TEXT,
                            lyricsOffset INTEGER NOT NULL DEFAULT 0,
                            romanizeLyrics INTEGER NOT NULL DEFAULT 1,
                            isDownloaded INTEGER NOT NULL DEFAULT 0,
                            isUploaded INTEGER NOT NULL DEFAULT 0,
                            isVideo INTEGER NOT NULL DEFAULT 0,
                            isEpisode INTEGER NOT NULL DEFAULT 0,
                            playbackPosition INTEGER DEFAULT NULL,
                            uploadEntityId TEXT DEFAULT NULL,
                            isCached INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent(),
                    )
                    db.execSQL("INSERT INTO song_new SELECT * FROM song")
                    db.execSQL("DROP TABLE song")
                    db.execSQL("ALTER TABLE song_new RENAME TO song")
                    db.execSQL("CREATE INDEX IF NOT EXISTS index_song_albumId ON song(albumId)")
                }

                // 3. Fix `album` table: same boolean default issue.
                if (!columnDefaultIs("album", "explicit", "0")) {
                    db.execSQL(
                        """
                        CREATE TABLE album_new (
                            id TEXT NOT NULL PRIMARY KEY,
                            playlistId TEXT,
                            title TEXT NOT NULL,
                            year INTEGER,
                            thumbnailUrl TEXT,
                            themeColor INTEGER,
                            songCount INTEGER NOT NULL,
                            duration INTEGER NOT NULL,
                            explicit INTEGER NOT NULL DEFAULT 0,
                            lastUpdateTime INTEGER NOT NULL,
                            bookmarkedAt INTEGER,
                            likedDate INTEGER,
                            inLibrary INTEGER,
                            isLocal INTEGER NOT NULL DEFAULT 0,
                            isUploaded INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent(),
                    )
                    db.execSQL("INSERT INTO album_new SELECT * FROM album")
                    db.execSQL("DROP TABLE album")
                    db.execSQL("ALTER TABLE album_new RENAME TO album")
                }

                // 4. Fix `artist` table: standalone has `cachedPageJson` column not in KMP.
                var hasCachedPageJson = false
                db.query("PRAGMA table_info(artist)").use { c ->
                    val nameIdx = c.getColumnIndexOrThrow("name")
                    while (c.moveToNext()) {
                        if (c.getString(nameIdx) == "cachedPageJson") {
                            hasCachedPageJson = true
                            break
                        }
                    }
                }
                if (hasCachedPageJson) {
                    db.execSQL(
                        """
                        CREATE TABLE artist_new (
                            id TEXT NOT NULL PRIMARY KEY,
                            name TEXT NOT NULL,
                            thumbnailUrl TEXT,
                            channelId TEXT,
                            lastUpdateTime INTEGER NOT NULL,
                            bookmarkedAt INTEGER,
                            isLocal INTEGER NOT NULL DEFAULT 0,
                            isPodcastChannel INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent(),
                    )
                    db.execSQL(
                        "INSERT INTO artist_new SELECT id, name, thumbnailUrl, channelId, lastUpdateTime, bookmarkedAt, isLocal, isPodcastChannel FROM artist",
                    )
                    db.execSQL("DROP TABLE artist")
                    db.execSQL("ALTER TABLE artist_new RENAME TO artist")
                }
            } finally {
                db.execSQL("PRAGMA foreign_keys = ON")
            }
        }
    }

val MIGRATION_37_38 =
    object : Migration(37, 38) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // No schema changes between 37 and 38; version bump only
        }
    }

val MIGRATION_36_37 =
    object : Migration(36, 37) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("PRAGMA foreign_keys = OFF")

            try {
                // 1. Handle speed_dial table rename / index column
                val sdCursor = db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='speed_dial_item'")
                val hasOldSd =
                    sdCursor.use { sdCursor ->
                        sdCursor.moveToFirst()
                    }
                if (hasOldSd) {
                    db.execSQL("ALTER TABLE speed_dial_item RENAME TO speed_dial")
                    db.execSQL("ALTER TABLE speed_dial ADD COLUMN `index` INTEGER NOT NULL DEFAULT 0")
                } else {
                    val pragmaCursor = db.query("PRAGMA table_info(speed_dial)")
                    var hasIndex = false
                    pragmaCursor.use { pragmaCursor ->
                        val nameIndex = pragmaCursor.getColumnIndexOrThrow("name")
                        while (pragmaCursor.moveToNext()) {
                            if (pragmaCursor.getString(nameIndex) == "index") {
                                hasIndex = true
                                break
                            }
                        }
                    }
                    if (!hasIndex) {
                        db.execSQL("ALTER TABLE speed_dial ADD COLUMN `index` INTEGER NOT NULL DEFAULT 0")
                    }
                }

                // Helper to check whether a column has a given literal default value
                fun columnDefaultIs(
                    db: SupportSQLiteDatabase,
                    table: String,
                    column: String,
                    expected: String,
                ): Boolean {
                    val c = db.query("PRAGMA table_info($table)")
                    return c.use { c ->
                        val nameIdx = c.getColumnIndexOrThrow("name")
                        val dfltIdx = c.getColumnIndexOrThrow("dflt_value")
                        var match = false
                        while (c.moveToNext()) {
                            if (c.getString(nameIdx) == column) {
                                match = c.getString(dfltIdx) == expected
                                break
                            }
                        }
                        match
                    }
                }

                // 2. Fix `song` table defaults (legacy used 0 instead of false)
                if (!columnDefaultIs(db, "song", "explicit", "false")) {
                    db.execSQL(
                        """
                        CREATE TABLE song_new (
                            id TEXT NOT NULL PRIMARY KEY,
                            title TEXT NOT NULL,
                            duration INTEGER NOT NULL,
                            thumbnailUrl TEXT,
                            albumId TEXT,
                            albumName TEXT,
                            explicit INTEGER NOT NULL DEFAULT 0,
                            year INTEGER,
                            date INTEGER,
                            dateModified INTEGER,
                            liked INTEGER NOT NULL,
                            likedDate INTEGER,
                            totalPlayTime INTEGER NOT NULL,
                            inLibrary INTEGER,
                            dateDownload INTEGER,
                            isLocal INTEGER NOT NULL DEFAULT 0,
                            libraryAddToken TEXT,
                            libraryRemoveToken TEXT,
                            lyricsOffset INTEGER NOT NULL DEFAULT 0,
                            romanizeLyrics INTEGER NOT NULL DEFAULT 1,
                            isDownloaded INTEGER NOT NULL DEFAULT 0,
                            isUploaded INTEGER NOT NULL DEFAULT 0,
                            isVideo INTEGER NOT NULL DEFAULT 0,
                            isEpisode INTEGER NOT NULL DEFAULT 0,
                            playbackPosition INTEGER DEFAULT NULL,
                            uploadEntityId TEXT DEFAULT NULL,
                            isCached INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent(),
                    )
                    db.execSQL("INSERT INTO song_new SELECT * FROM song")
                    db.execSQL("DROP TABLE song")
                    db.execSQL("ALTER TABLE song_new RENAME TO song")
                    db.execSQL("CREATE INDEX IF NOT EXISTS index_song_albumId ON song(albumId)")
                }

                // 3. Fix `album` table defaults
                if (!columnDefaultIs(db, "album", "explicit", "false")) {
                    db.execSQL(
                        """
                        CREATE TABLE album_new (
                            id TEXT NOT NULL PRIMARY KEY,
                            playlistId TEXT,
                            title TEXT NOT NULL,
                            year INTEGER,
                            thumbnailUrl TEXT,
                            themeColor INTEGER,
                            songCount INTEGER NOT NULL,
                            duration INTEGER NOT NULL,
                            explicit INTEGER NOT NULL DEFAULT 0,
                            lastUpdateTime INTEGER NOT NULL,
                            bookmarkedAt INTEGER,
                            likedDate INTEGER,
                            inLibrary INTEGER,
                            isLocal INTEGER NOT NULL DEFAULT 0,
                            isUploaded INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent(),
                    )
                    db.execSQL("INSERT INTO album_new SELECT * FROM album")
                    db.execSQL("DROP TABLE album")
                    db.execSQL("ALTER TABLE album_new RENAME TO album")
                }
            } finally {
                db.execSQL("PRAGMA foreign_keys = ON")
            }
        }
    }

actual fun getDatabaseBuilder(context: Any?): RoomDatabase.Builder<MusicDatabase> {
    val appContext = context as? Context ?: throw IllegalArgumentException("Context is required for Android")
    val dbFile = appContext.getDatabasePath("song.db")
    checkAndroidDatabaseVersion(appContext)
    return Room
        .databaseBuilder<MusicDatabase>(
            context = appContext,
            name = dbFile.absolutePath,
        ).addMigrations(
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
            MIGRATION_46_47,
            MIGRATION_47_48,
            MIGRATION_48_49,
            MIGRATION_49_50,
            MIGRATION_50_51,
            MIGRATION_51_52,
            MIGRATION_52_53,
            MIGRATION_53_54,
            MIGRATION_54_55,
            MIGRATION_55_56,
            MIGRATION_56_57,
            MIGRATION_57_58,
            MIGRATION_58_59,
            MIGRATION_59_60,
            MIGRATION_60_61,
            MIGRATION_61_62,
        )
}

fun checkAndroidDatabaseVersion(context: Context) {
    val dbFile = context.getDatabasePath("song.db")
    if (dbFile.isFile) {
        // Read-only SQLite sees a newer version still in the WAL without checkpointing it.
        val version =
            runCatching {
                SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READONLY) { }.use { it.version }
            }.getOrNull()
        // An unreadable version must leave the existing library recovery path reachable.
        version?.let(::checkDatabaseVersion)
    }
}
