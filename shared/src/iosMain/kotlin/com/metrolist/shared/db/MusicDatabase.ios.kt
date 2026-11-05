package com.metrolist.shared.db

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.driver.bundled.SQLITE_OPEN_READONLY
import androidx.sqlite.execSQL
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask

val MIGRATION_61_62 =
    object : Migration(61, 62) {
        override fun migrate(connection: SQLiteConnection) {
            MIGRATION_61_62_SQL.forEach { connection.execSQL(it) }
        }
    }

val MIGRATION_60_61 =
    object : Migration(60, 61) {
        override fun migrate(connection: SQLiteConnection) {
            MIGRATION_60_61_SQL.forEach { connection.execSQL(it) }
        }
    }

val MIGRATION_59_60 =
    object : Migration(59, 60) {
        override fun migrate(connection: SQLiteConnection) {
            MIGRATION_59_60_SQL.forEach { connection.execSQL(it) }
        }
    }

val MIGRATION_58_59 =
    object : Migration(58, 59) {
        override fun migrate(connection: SQLiteConnection) {
            MIGRATION_58_59_SQL.forEach { connection.execSQL(it) }
        }
    }

val MIGRATION_57_58 =
    object : Migration(57, 58) {
        override fun migrate(connection: SQLiteConnection) {
            MIGRATION_57_58_SQL.forEach { connection.execSQL(it) }
        }
    }

val MIGRATION_45_46 =
    object : Migration(45, 46) {
        override fun migrate(connection: SQLiteConnection) {
            MIGRATION_45_46_SQL.forEach { connection.execSQL(it) }
        }
    }

val MIGRATION_46_47 =
    object : Migration(46, 47) {
        override fun migrate(connection: SQLiteConnection) {
            MIGRATION_46_47_SQL.forEach { connection.execSQL(it) }
        }
    }

val MIGRATION_47_48 =
    object : Migration(47, 48) {
        override fun migrate(connection: SQLiteConnection) {
            MIGRATION_47_48_SQL.forEach { connection.execSQL(it) }
        }
    }

val MIGRATION_48_49 =
    object : Migration(48, 49) {
        override fun migrate(connection: SQLiteConnection) {
            MIGRATION_48_49_SQL.forEach { connection.execSQL(it) }
        }
    }

val MIGRATION_51_52 =
    object : Migration(51, 52) {
        override fun migrate(connection: SQLiteConnection) {
            MIGRATION_51_52_SQL.forEach { connection.execSQL(it) }
        }
    }

val MIGRATION_52_53 =
    object : Migration(52, 53) {
        override fun migrate(connection: SQLiteConnection) {
            MIGRATION_52_53_SQL.forEach { connection.execSQL(it) }
        }
    }

val MIGRATION_56_57 =
    object : Migration(56, 57) {
        override fun migrate(connection: SQLiteConnection) {
            MIGRATION_56_57_SQL.forEach { connection.execSQL(it) }
        }
    }

val MIGRATION_55_56 =
    object : Migration(55, 56) {
        override fun migrate(connection: SQLiteConnection) {
            MIGRATION_55_56_SQL.forEach { connection.execSQL(it) }
        }
    }

val MIGRATION_54_55 =
    object : Migration(54, 55) {
        override fun migrate(connection: SQLiteConnection) {
            MIGRATION_54_55_SQL.forEach { connection.execSQL(it) }
        }
    }

val MIGRATION_53_54 =
    object : Migration(53, 54) {
        override fun migrate(connection: SQLiteConnection) {
            MIGRATION_53_54_SQL.forEach { connection.execSQL(it) }
        }
    }

val MIGRATION_50_51 =
    object : Migration(50, 51) {
        override fun migrate(connection: SQLiteConnection) {
            MIGRATION_50_51_SQL.forEach { connection.execSQL(it) }
        }
    }

val MIGRATION_49_50 =
    object : Migration(49, 50) {
        override fun migrate(connection: SQLiteConnection) {
            MIGRATION_49_50_SQL.forEach { connection.execSQL(it) }
        }
    }

val MIGRATION_44_45 =
    object : Migration(44, 45) {
        override fun migrate(connection: SQLiteConnection) {
            MIGRATION_44_45_SQL.forEach { connection.execSQL(it) }
        }
    }

val MIGRATION_39_40 =
    object : Migration(39, 40) {
        override fun migrate(connection: SQLiteConnection) {
            MIGRATION_39_40_SQL.forEach { connection.execSQL(it) }
        }
    }

val MIGRATION_40_41 =
    object : Migration(40, 41) {
        override fun migrate(connection: SQLiteConnection) {
            MIGRATION_40_41_SQL.forEach { connection.execSQL(it) }
        }
    }

val MIGRATION_41_42 =
    object : Migration(41, 42) {
        override fun migrate(connection: SQLiteConnection) {
            MIGRATION_41_42_SQL.forEach { connection.execSQL(it) }
        }
    }

val MIGRATION_42_43 =
    object : Migration(42, 43) {
        override fun migrate(connection: SQLiteConnection) {
            MIGRATION_42_43_SQL.forEach { connection.execSQL(it) }
        }
    }

val MIGRATION_43_44 =
    object : Migration(43, 44) {
        override fun migrate(connection: SQLiteConnection) {
            MIGRATION_43_44_SQL.forEach { connection.execSQL(it) }
        }
    }

val MIGRATION_38_39 =
    object : Migration(38, 39) {
        override fun migrate(connection: SQLiteConnection) {
            // iOS starts clean
        }
    }

val MIGRATION_37_38 =
    object : Migration(37, 38) {
        override fun migrate(connection: SQLiteConnection) {
            // No schema changes
        }
    }

val MIGRATION_36_37 =
    object : Migration(36, 37) {
        override fun migrate(connection: SQLiteConnection) {
            // No schema changes
        }
    }

@OptIn(ExperimentalForeignApi::class)
internal fun iosDatabaseFilePath(): String {
    val paths = NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true)
    val metrolistDir = "${requireNotNull(paths.firstOrNull() as? String)}/metrolist"
    val fileManager = NSFileManager.defaultManager
    check(
        fileManager.fileExistsAtPath(metrolistDir) ||
            fileManager.createDirectoryAtPath(metrolistDir, withIntermediateDirectories = true, attributes = null, error = null),
    )
    return "$metrolistDir/metrolist.db"
}

@OptIn(ExperimentalForeignApi::class)
actual fun getDatabaseBuilder(context: Any?): RoomDatabase.Builder<MusicDatabase> =
    getIosDatabaseBuilder(context as? String ?: iosDatabaseFilePath())

internal fun getIosDatabaseBuilder(path: String): RoomDatabase.Builder<MusicDatabase> {
    if (NSFileManager.defaultManager.fileExistsAtPath(path)) {
        val version =
            runCatching {
                BundledSQLiteDriver().open(path, SQLITE_OPEN_READONLY).use { connection ->
                    connection.prepare("PRAGMA user_version").use { statement ->
                        if (statement.step()) statement.getLong(0).toInt() else null
                    }
                }
            }.getOrNull()
        // An unreadable version must leave the existing library recovery path reachable.
        version?.let(::checkDatabaseVersion)
    }
    return Room
        .databaseBuilder<MusicDatabase>(name = path)
        .setDriver(BundledSQLiteDriver())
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
