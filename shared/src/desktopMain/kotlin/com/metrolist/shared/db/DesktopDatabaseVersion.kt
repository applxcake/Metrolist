package com.metrolist.shared.db

import org.sqlite.SQLiteConfig
import java.io.File
import java.sql.DriverManager

class DesktopDatabaseVersionException(
    val databaseVersion: Int,
    val supportedVersion: Int,
) : IllegalStateException()

internal fun checkDesktopDatabaseVersion(dbFile: File) {
    if (!dbFile.isFile) return
    val config = SQLiteConfig().apply { setReadOnly(true) }
    DriverManager.getConnection("jdbc:sqlite:${dbFile.absolutePath}", config.toProperties()).use { connection ->
        connection.createStatement().use { statement ->
            statement.executeQuery("PRAGMA user_version").use { result ->
                if (result.next()) {
                    val version = result.getInt(1)
                    if (version > DATABASE_VERSION) throw DesktopDatabaseVersionException(version, DATABASE_VERSION)
                }
            }
        }
    }
}
