package com.metrolist.shared.db

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import java.io.File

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
        ).addMigrations(MIGRATION_36_37)
}
