/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.backup

import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.os.Process
import com.metrolist.android.playback.MusicService
import com.metrolist.shared.db.MusicDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class BackupRestoreManager(
    private val context: Context,
    private val database: MusicDatabase,
) {
    suspend fun backup(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            checkpointDatabase()
            context.contentResolver.openOutputStream(uri)?.use { rawOutput ->
                ZipOutputStream(rawOutput.buffered()).use { zip ->
                    settingsFile().takeIf { it.exists() }?.let { file ->
                        zip.putNextEntry(ZipEntry(SETTINGS_FILE_NAME))
                        file.inputStream().buffered().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }

                    val dbPath = database.openHelper.writableDatabase.path
                    if (dbPath != null) {
                        File(dbPath).takeIf { it.exists() }?.let { file ->
                            zip.putNextEntry(ZipEntry(DATABASE_FILE_NAME))
                            file.inputStream().buffered().use { it.copyTo(zip) }
                            zip.closeEntry()
                        }
                    }
                }
            } ?: error("Could not open backup destination")
        }
    }

    suspend fun restore(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val currentDbPath = database.openHelper.writableDatabase.path ?: error("Database path unavailable")
            val currentDbVersion = database.openHelper.writableDatabase.version
            val stagedDb = File(context.cacheDir, "restore-$DATABASE_FILE_NAME")
            val stagedSettings = File(context.cacheDir, "restore-$SETTINGS_FILE_NAME")

            stagedDb.delete()
            stagedSettings.delete()

            var foundDb = false
            var foundSettings = false
            context.contentResolver.openInputStream(uri)?.use { rawInput ->
                ZipInputStream(rawInput.buffered()).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        when (entry.name) {
                            DATABASE_FILE_NAME -> {
                                foundDb = true
                                stagedDb.outputStream().buffered().use { zip.copyTo(it) }
                            }
                            SETTINGS_FILE_NAME -> {
                                foundSettings = true
                                stagedSettings.outputStream().buffered().use { zip.copyTo(it) }
                            }
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
            } ?: error("Could not open backup")

            if (!foundDb && !foundSettings) {
                error("Backup does not contain Metrolist data")
            }

            if (foundDb) {
                val backupDbVersion = readDatabaseVersion(stagedDb)
                if (backupDbVersion > currentDbVersion) {
                    throw IncompatibleBackupException()
                }
            }

            withContext(Dispatchers.Main) {
                context.stopService(Intent(context, MusicService::class.java))
            }
            delay(500)
            database.close()

            if (foundDb) {
                promoteDatabase(stagedDb, File(currentDbPath))
            }

            if (foundSettings) {
                promoteSettings(stagedSettings, settingsFile())
            }

            stagedDb.delete()
            stagedSettings.delete()

            withContext(Dispatchers.Main) {
                val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                }
                if (launchIntent != null) {
                    context.startActivity(launchIntent)
                }
                // DataStore and Room keep process-wide caches, so the restored files must only
                // be observed by a fresh process.
                Process.killProcess(Process.myPid())
            }
        }
    }

    private fun checkpointDatabase() {
        database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").close()
    }

    private fun promoteDatabase(stagedDb: File, currentDb: File) {
        val backupDb = File(currentDb.path + ".restore_backup")
        val stagedLiveDb = File(currentDb.path + ".restore_staged")
        backupDb.delete()
        stagedLiveDb.delete()
        File(currentDb.path + "-wal").delete()
        File(currentDb.path + "-shm").delete()

        stagedDb.copyTo(stagedLiveDb, overwrite = true)
        if (currentDb.exists() && !currentDb.renameTo(backupDb)) {
            error("Failed to preserve current database")
        }
        if (!stagedLiveDb.renameTo(currentDb)) {
            if (backupDb.exists()) backupDb.renameTo(currentDb)
            error("Failed to promote restored database")
        }
        backupDb.delete()
    }

    private fun readDatabaseVersion(file: File): Int =
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { database ->
            val integrityCheck =
                database.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                    cursor.moveToFirst() && cursor.getString(0) == "ok"
                }
            check(integrityCheck) { "Backup database failed integrity check" }
            database.version
        }

    private fun promoteSettings(stagedSettings: File, currentSettings: File) {
        currentSettings.parentFile?.mkdirs()
        val backupSettings = File(currentSettings.path + ".restore_backup")
        val stagedLiveSettings = File(currentSettings.path + ".restore_staged")
        backupSettings.delete()
        stagedLiveSettings.delete()

        stagedSettings.copyTo(stagedLiveSettings, overwrite = true)
        if (currentSettings.exists() && !currentSettings.renameTo(backupSettings)) {
            error("Failed to preserve current settings")
        }
        if (!stagedLiveSettings.renameTo(currentSettings)) {
            if (backupSettings.exists()) backupSettings.renameTo(currentSettings)
            error("Failed to promote restored settings")
        }
        backupSettings.delete()
    }

    private fun settingsFile(): File = File(context.filesDir, "datastore/$SETTINGS_FILE_NAME")

    class IncompatibleBackupException : Exception("Backup database version is newer than this app")

    companion object {
        private const val DATABASE_FILE_NAME = "song.db"
        private const val SETTINGS_FILE_NAME = "settings.preferences_pb"
    }
}
