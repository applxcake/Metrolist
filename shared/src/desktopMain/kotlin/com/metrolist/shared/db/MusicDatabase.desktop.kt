package com.metrolist.shared.db

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.getGeneratedDatabaseConstructor
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import java.io.File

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
    val dbFile = File(System.getProperty("user.home"), ".metrolist/metrolist.db")
    dbFile.parentFile.mkdirs() // Ensure the directory exists
    return Room
        .databaseBuilder<MusicDatabase>(
            name = dbFile.absolutePath,
        ).addMigrations(MIGRATION_36_37, MIGRATION_37_38, MIGRATION_38_39)
}


