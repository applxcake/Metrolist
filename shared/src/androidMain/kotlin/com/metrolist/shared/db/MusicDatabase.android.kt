/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.db

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_45_46 =
    object : Migration(45, 46) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(REMOVE_CORRUPTED_LOCAL_PLAYLISTS_SQL)
        }
    }

val MIGRATION_44_45 =
    object : Migration(44, 45) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE lyrics ADD COLUMN offsetMs INTEGER NOT NULL DEFAULT 0")
            db.execSQL(
                """
                UPDATE lyrics
                SET offsetMs = COALESCE(
                    (SELECT lyricsOffset FROM song WHERE song.id = lyrics.id),
                    0
                )
                """.trimIndent(),
            )
            db.execSQL("UPDATE speed_dial SET type = 'PODCAST' WHERE type = 'PLAYLIST' AND id LIKE 'MPSP%'")
        }
    }

val MIGRATION_39_40 =
    object : Migration(39, 40) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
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
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE cached_audio ADD COLUMN kind TEXT NOT NULL DEFAULT 'CACHE'")
        }
    }

val MIGRATION_41_42 =
    object : Migration(41, 42) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE event ADD COLUMN source TEXT NOT NULL DEFAULT 'LOCAL'")
            db.execSQL("ALTER TABLE event ADD COLUMN remoteFeedbackToken TEXT")
            db.execSQL("ALTER TABLE event ADD COLUMN remoteSynced INTEGER NOT NULL DEFAULT false")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_event_remoteFeedbackToken ON event(remoteFeedbackToken)")
        }
    }

val MIGRATION_42_43 =
    object : Migration(42, 43) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE lyrics ADD COLUMN translationSourceHash TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE lyrics ADD COLUMN translationConfigKey TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE lyrics ADD COLUMN translationNotNeeded INTEGER NOT NULL DEFAULT false")
        }
    }

val MIGRATION_43_44 =
    object : Migration(43, 44) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE playlist ADD COLUMN description TEXT")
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

                // 2. Fix `song` table: standalone used `DEFAULT 0` for some booleans.
                //    KMP's 36→37 migration already recreated them with `DEFAULT false`.
                if (!columnDefaultIs("song", "explicit", "false")) {
                    db.execSQL(
                        """
                        CREATE TABLE song_new (
                            id TEXT NOT NULL PRIMARY KEY,
                            title TEXT NOT NULL,
                            duration INTEGER NOT NULL,
                            thumbnailUrl TEXT,
                            albumId TEXT,
                            albumName TEXT,
                            explicit INTEGER NOT NULL DEFAULT false,
                            year INTEGER,
                            date INTEGER,
                            dateModified INTEGER,
                            liked INTEGER NOT NULL,
                            likedDate INTEGER,
                            totalPlayTime INTEGER NOT NULL,
                            inLibrary INTEGER,
                            dateDownload INTEGER,
                            isLocal INTEGER NOT NULL DEFAULT false,
                            libraryAddToken TEXT,
                            libraryRemoveToken TEXT,
                            lyricsOffset INTEGER NOT NULL DEFAULT 0,
                            romanizeLyrics INTEGER NOT NULL DEFAULT true,
                            isDownloaded INTEGER NOT NULL DEFAULT false,
                            isUploaded INTEGER NOT NULL DEFAULT false,
                            isVideo INTEGER NOT NULL DEFAULT false,
                            isEpisode INTEGER NOT NULL DEFAULT false,
                            playbackPosition INTEGER DEFAULT NULL,
                            uploadEntityId TEXT DEFAULT NULL,
                            isCached INTEGER NOT NULL DEFAULT false
                        )
                        """.trimIndent(),
                    )
                    db.execSQL("INSERT INTO song_new SELECT * FROM song")
                    db.execSQL("DROP TABLE song")
                    db.execSQL("ALTER TABLE song_new RENAME TO song")
                    db.execSQL("CREATE INDEX IF NOT EXISTS index_song_albumId ON song(albumId)")
                }

                // 3. Fix `album` table: same boolean default issue.
                if (!columnDefaultIs("album", "explicit", "false")) {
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
                            explicit INTEGER NOT NULL DEFAULT false,
                            lastUpdateTime INTEGER NOT NULL,
                            bookmarkedAt INTEGER,
                            likedDate INTEGER,
                            inLibrary INTEGER,
                            isLocal INTEGER NOT NULL DEFAULT false,
                            isUploaded INTEGER NOT NULL DEFAULT false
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
                            isLocal INTEGER NOT NULL DEFAULT false,
                            isPodcastChannel INTEGER NOT NULL DEFAULT false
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
                            explicit INTEGER NOT NULL DEFAULT false,
                            year INTEGER,
                            date INTEGER,
                            dateModified INTEGER,
                            liked INTEGER NOT NULL,
                            likedDate INTEGER,
                            totalPlayTime INTEGER NOT NULL,
                            inLibrary INTEGER,
                            dateDownload INTEGER,
                            isLocal INTEGER NOT NULL DEFAULT false,
                            libraryAddToken TEXT,
                            libraryRemoveToken TEXT,
                            lyricsOffset INTEGER NOT NULL DEFAULT 0,
                            romanizeLyrics INTEGER NOT NULL DEFAULT true,
                            isDownloaded INTEGER NOT NULL DEFAULT false,
                            isUploaded INTEGER NOT NULL DEFAULT false,
                            isVideo INTEGER NOT NULL DEFAULT false,
                            isEpisode INTEGER NOT NULL DEFAULT false,
                            playbackPosition INTEGER DEFAULT NULL,
                            uploadEntityId TEXT DEFAULT NULL,
                            isCached INTEGER NOT NULL DEFAULT false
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
                            explicit INTEGER NOT NULL DEFAULT false,
                            lastUpdateTime INTEGER NOT NULL,
                            bookmarkedAt INTEGER,
                            likedDate INTEGER,
                            inLibrary INTEGER,
                            isLocal INTEGER NOT NULL DEFAULT false,
                            isUploaded INTEGER NOT NULL DEFAULT false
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
        )
}
