/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.backup

import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.os.Build
import android.os.Process
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.metrolist.android.playback.MusicService
import com.metrolist.shared.backup.BACKUP_DATABASE_ENTRY
import com.metrolist.shared.backup.BACKUP_MANIFEST_ENTRY
import com.metrolist.shared.backup.BACKUP_SETTINGS_ENTRY
import com.metrolist.shared.backup.BackupArchiveLimits
import com.metrolist.shared.backup.BackupManifest
import com.metrolist.shared.backup.BackupPlatform
import com.metrolist.shared.backup.LEGACY_SETTINGS_ENTRY
import com.metrolist.shared.backup.copyLegacyBackupTables
import com.metrolist.shared.backup.requireSupportedFormat
import com.metrolist.shared.backup.shouldConvertRestoredDatabase
import com.metrolist.shared.backup.shouldMigrateDatabaseLikes
import com.metrolist.shared.backup.withLegacyArtistNameAliases
import com.metrolist.shared.db.DATABASE_VERSION
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.db.getDatabaseBuilder
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.ArtistNameAliases
import com.metrolist.shared.settings.PortableSettings
import com.metrolist.shared.settings.Settings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.time.Duration.Companion.milliseconds

internal fun createFrameworkDatabaseSnapshot(
    database: SQLiteDatabase,
    source: File,
    destination: File,
) {
    check(File(database.path).canonicalFile == source.canonicalFile) { "Unexpected database snapshot source" }
    check(source.canonicalFile != destination.canonicalFile) { "Database snapshot must not replace its source" }
    check(destination.parentFile?.let { it.mkdirs() || it.isDirectory } != false) { "Could not create snapshot directory" }
    destination.delete()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        database.execSQL("VACUUM main INTO '${destination.canonicalPath.sqliteLiteral()}'")
        return
    }

    // Android 9 compatibility WAL is not reflected by isWriteAheadLoggingEnabled.
    val wasWriteAheadLoggingEnabled =
        database.rawQuery("PRAGMA journal_mode", null).use { cursor ->
            check(cursor.moveToFirst()) { "Could not read database journal mode" }
            cursor.getString(0).equals("wal", ignoreCase = true)
        }
    database.disableWriteAheadLogging()
    try {
        database.rawQuery("PRAGMA journal_mode", null).use { cursor ->
            check(cursor.moveToFirst() && !cursor.getString(0).equals("wal", ignoreCase = true)) {
                "Could not disable write-ahead logging for snapshot"
            }
        }
        database.beginTransaction()
        try {
            source.copyTo(destination, overwrite = true)
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
    } finally {
        if (wasWriteAheadLoggingEnabled) {
            check(database.enableWriteAheadLogging()) { "Could not restore write-ahead logging" }
        }
    }
}

private fun String.sqliteLiteral(): String = replace("'", "''")

class BackupRestoreManager(
    private val context: Context,
    private val database: MusicDatabase,
    private val applicationScope: CoroutineScope,
) {
    suspend fun backup(uri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val databasePath = database.openHelper.writableDatabase.path ?: error("Database path unavailable")
                val snapshot = File(context.cacheDir, "backup-$BACKUP_DATABASE_ENTRY").canonicalFile
                val archive = File(context.cacheDir, "metrolist-backup.zip.tmp").canonicalFile
                check(snapshot.parentFile?.let { it.mkdirs() || it.isDirectory } != false) { "Could not create backup directory" }
                snapshot.delete()
                archive.delete()
                try {
                    createDatabaseSnapshot(File(databasePath), snapshot)
                    ZipOutputStream(archive.outputStream().buffered()).use { zip ->
                        zip.putNextEntry(ZipEntry(BACKUP_MANIFEST_ENTRY))
                        zip.write(
                            json
                                .encodeToString(
                                    BackupManifest.serializer(),
                                    BackupManifest(
                                        BackupManifest.CURRENT_FORMAT_VERSION,
                                        BackupPlatform.ANDROID,
                                        readDatabaseVersion(snapshot),
                                    ),
                                ).toByteArray(),
                        )
                        zip.closeEntry()
                        zip.putNextEntry(ZipEntry(BACKUP_SETTINGS_ENTRY))
                        zip.write(
                            json.encodeToString(PortableSettings.serializer(), Settings.shared.exportBackupSettings()).toByteArray(),
                        )
                        zip.closeEntry()
                        zip.putNextEntry(ZipEntry(BACKUP_DATABASE_ENTRY))
                        snapshot.inputStream().buffered().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                    context.contentResolver.openOutputStream(uri, "wt")?.use { output ->
                        archive.inputStream().buffered().use { it.copyTo(output) }
                        output.flush()
                    } ?: error("Could not open backup destination")
                } finally {
                    snapshot.delete()
                    archive.delete()
                }
            }
        }

    suspend fun restore(uri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            var restoreStage = RestoreStage.READING_BACKUP
            runCatching {
                val currentDbPath = database.openHelper.writableDatabase.path ?: error("Database path unavailable")
                val currentDbVersion = database.openHelper.writableDatabase.version
                val stagedDb = File(context.cacheDir, "restore-$BACKUP_DATABASE_ENTRY")
                val stagedSettings = File(context.cacheDir, "restore-$BACKUP_SETTINGS_ENTRY")
                val stagedLegacySettings = File(context.cacheDir, "restore-$LEGACY_SETTINGS_ENTRY")

                stagedDb.delete()
                stagedSettings.delete()
                stagedLegacySettings.delete()

                var aliasJson: String? = null
                var foundDb = false
                var foundSettings = false
                var foundLegacySettings = false
                var manifest: BackupManifest? = null
                var entryCount = 0
                var extractedBytes = 0L
                context.contentResolver.openInputStream(uri)?.use { rawInput ->
                    ZipInputStream(rawInput.buffered()).use { zip ->
                        var entry = zip.nextEntry
                        while (entry != null) {
                            check(++entryCount <= BackupArchiveLimits.ENTRY_COUNT) { "Backup contains too many entries" }
                            when (entry.name) {
                                BACKUP_DATABASE_ENTRY -> {
                                    check(!foundDb) { "Backup contains duplicate database entries" }
                                    foundDb = true
                                    extractedBytes +=
                                        stagedDb.outputStream().buffered().use {
                                            zip.copyTo(it, BackupArchiveLimits.DATABASE_BYTES)
                                        }
                                }

                                BACKUP_SETTINGS_ENTRY -> {
                                    check(!foundSettings) { "Backup contains duplicate settings entries" }
                                    foundSettings = true
                                    extractedBytes +=
                                        stagedSettings.outputStream().buffered().use {
                                            zip.copyTo(it, BackupArchiveLimits.SETTINGS_BYTES)
                                        }
                                }

                                LEGACY_SETTINGS_ENTRY -> {
                                    check(!foundLegacySettings) { "Backup contains duplicate legacy settings entries" }
                                    foundLegacySettings = true
                                    extractedBytes +=
                                        stagedLegacySettings.outputStream().buffered().use {
                                            zip.copyTo(it, BackupArchiveLimits.SETTINGS_BYTES)
                                        }
                                }

                                ArtistNameAliases.BACKUP_FILENAME -> {
                                    check(aliasJson == null) { "Backup contains duplicate artist aliases" }
                                    val bytes = zip.readLimited(BackupArchiveLimits.SETTINGS_BYTES)
                                    extractedBytes += bytes.size
                                    aliasJson = bytes.decodeToString()
                                }

                                BACKUP_MANIFEST_ENTRY -> {
                                    check(manifest == null) { "Backup contains duplicate manifests" }
                                    val bytes = zip.readLimited(BackupArchiveLimits.MANIFEST_BYTES)
                                    extractedBytes += bytes.size
                                    manifest = json.decodeFromString(BackupManifest.serializer(), bytes.decodeToString())
                                }

                                "$BACKUP_DATABASE_ENTRY-wal", "$BACKUP_DATABASE_ENTRY-shm" -> {
                                    extractedBytes += zip.discard(BackupArchiveLimits.DATABASE_BYTES)
                                }

                                else -> {
                                    extractedBytes += zip.discard(BackupArchiveLimits.UNKNOWN_ENTRY_BYTES)
                                }
                            }
                            check(extractedBytes <= BackupArchiveLimits.TOTAL_UNCOMPRESSED_BYTES) { "Backup is too large" }
                            zip.closeEntry()
                            entry = zip.nextEntry
                        }
                    }
                } ?: error("Could not open backup")

                if (!foundDb && !foundSettings && !foundLegacySettings && aliasJson == null) {
                    error("Backup does not contain Metrolist data")
                }
                manifest?.requireSupportedFormat()

                restoreStage = RestoreStage.READING_SETTINGS
                var restoredSettings =
                    if (foundSettings) {
                        json
                            .decodeFromString(
                                PortableSettings.serializer(),
                                stagedSettings.readText(),
                            ).also(Settings.shared::validatePortableSettings)
                    } else if (foundLegacySettings) {
                        readLegacySettings(stagedLegacySettings)
                    } else {
                        null
                    }

                aliasJson?.let { restoredSettings = restoredSettings.withLegacyArtistNameAliases(it) }

                if (foundDb) {
                    restoreStage = RestoreStage.VALIDATING_DATABASE
                    val backupMetadata = readDatabaseMetadata(stagedDb)
                    check(backupMetadata.version > 0) { "Backup database version is missing or invalid" }
                    if (backupMetadata.version > currentDbVersion) {
                        throw IncompatibleBackupException(backupMetadata.version, currentDbVersion)
                    }
                    val currentIdentityHash = readRoomIdentityHash(File(currentDbPath))
                    val requiresConversion =
                        shouldConvertRestoredDatabase(
                            backupVersion = backupMetadata.version,
                            backupIdentityHash = backupMetadata.identityHash,
                            currentVersion = currentDbVersion,
                            currentIdentityHash = currentIdentityHash,
                        )
                    if (requiresConversion) {
                        restoreStage = RestoreStage.CONVERTING_DATABASE
                        convertLegacyDatabase(stagedDb, File(currentDbPath))
                    }
                }

                val previousSettings = Settings.shared.exportBackupSettings()
                val migrateDatabaseLikes =
                    shouldMigrateDatabaseLikes(restoredSettings?.entries?.mapTo(mutableSetOf()) { it.key })
                var databaseLikedSongs = emptyList<SongItem>()
                var databaseRollback: DatabaseRollback? = null

                try {
                    restoreStage = RestoreStage.STOPPING_APP
                    withContext(Dispatchers.Main) {
                        context.stopService(Intent(context, MusicService::class.java))
                    }
                    delay(500.milliseconds)
                    if (foundDb) {
                        applicationScope.coroutineContext[Job]?.cancelAndJoin()
                        database.close()
                    }
                    restoreStage = RestoreStage.INSTALLING_DATABASE
                    if (foundDb) databaseRollback = promoteDatabase(stagedDb, File(currentDbPath))
                    restoreStage = RestoreStage.VERIFYING_DATABASE
                    if (foundDb) {
                        val verifiedLikes = verifyRestoredDatabaseOpens()
                        if (migrateDatabaseLikes) databaseLikedSongs = verifiedLikes
                    }
                    restoreStage = RestoreStage.APPLYING_SETTINGS
                    if (restoredSettings == null) ArtistNameAliases.restore(emptyMap())
                    restoredSettings?.let(Settings.shared::importBackupSettings)
                    if (foundDb && migrateDatabaseLikes) {
                        Settings.shared.likedSongsJson = json.encodeToString(databaseLikedSongs)
                        Settings.shared.likedSongIds = databaseLikedSongs.joinToString(",") { it.id }
                    }
                    restoreStage = RestoreStage.RESTARTING_APP
                    scheduleRestart()
                    databaseRollback?.commit()
                    stagedDb.delete()
                    stagedSettings.delete()
                    stagedLegacySettings.delete()
                    withContext(Dispatchers.Main) {
                        Process.killProcess(Process.myPid())
                    }
                } catch (error: Throwable) {
                    runCatching { databaseRollback?.rollback() }.onFailure(error::addSuppressed)
                    runCatching { Settings.shared.restoreBackupSettingsSnapshot(previousSettings) }.onFailure(error::addSuppressed)
                    if (foundDb) {
                        runCatching { scheduleRestart() }
                        withContext(Dispatchers.Main) { Process.killProcess(Process.myPid()) }
                    }
                    throw error
                }
            }.recoverCatching { error ->
                if (error is CancellationException || error is RestoreException) throw error
                throw RestoreFailedException(restoreStage, error)
            }
        }

    private fun createDatabaseSnapshot(
        source: File,
        destination: File,
    ) {
        val writableDatabase = database.openHelper.writableDatabase
        val openPath = writableDatabase.path ?: error("Database path unavailable")
        check(File(openPath).canonicalFile == source.canonicalFile) { "Unexpected database snapshot source" }
        check(source.canonicalFile != destination.canonicalFile) { "Database snapshot must not replace its source" }
        check(destination.parentFile?.let { it.mkdirs() || it.isDirectory } != false) { "Could not create snapshot directory" }
        destination.delete()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            writableDatabase.execSQL("VACUUM main INTO '${destination.canonicalPath.sqliteLiteral()}'")
        } else {
            copyLockedDatabaseSnapshot(writableDatabase, source, destination)
        }
        readDatabaseVersion(destination)
    }

    private fun copyLockedDatabaseSnapshot(
        writableDatabase: SupportSQLiteDatabase,
        source: File,
        destination: File,
    ) {
        val wasWriteAheadLoggingEnabled =
            writableDatabase.query("PRAGMA journal_mode").use { cursor ->
                check(cursor.moveToFirst()) { "Could not read database journal mode" }
                cursor.getString(0).equals("wal", ignoreCase = true)
            }
        writableDatabase.disableWriteAheadLogging()
        try {
            writableDatabase.query("PRAGMA journal_mode").use { cursor ->
                check(cursor.moveToFirst() && !cursor.getString(0).equals("wal", ignoreCase = true)) {
                    "Could not disable write-ahead logging for snapshot"
                }
            }
            writableDatabase.beginTransaction()
            try {
                source.copyTo(destination, overwrite = true)
                writableDatabase.setTransactionSuccessful()
            } finally {
                writableDatabase.endTransaction()
            }
        } finally {
            if (wasWriteAheadLoggingEnabled) {
                check(writableDatabase.enableWriteAheadLogging()) { "Could not restore write-ahead logging" }
            }
        }
    }

    private fun java.io.InputStream.copyTo(
        output: java.io.OutputStream,
        maxBytes: Long,
    ): Long {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = read(buffer)
            if (read < 0) break
            total += read
            check(total <= maxBytes) { "Backup entry is too large" }
            output.write(buffer, 0, read)
        }
        return total
    }

    private fun java.io.InputStream.readLimited(maxBytes: Long): ByteArray =
        java.io.ByteArrayOutputStream().use { output ->
            copyTo(output, maxBytes)
            output.toByteArray()
        }

    private fun java.io.InputStream.discard(maxBytes: Long): Long =
        copyTo(
            object : java.io.OutputStream() {
                override fun write(value: Int) = Unit
            },
            maxBytes,
        )

    private suspend fun readLegacySettings(file: File): PortableSettings {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        return try {
            val store = PreferenceDataStoreFactory.create(scope = scope) { file }
            val values =
                store.data
                    .first()
                    .asMap()
                    .mapKeys { it.key.name }
            Settings.shared.portableSettingsFromLegacy(values).also(Settings.shared::validatePortableSettings)
        } finally {
            scope.cancel()
        }
    }

    internal fun convertLegacyDatabase(
        legacy: File,
        current: File,
    ) {
        val legacyVersion = readDatabaseVersion(legacy)
        val converted = File(context.cacheDir, "converted-$BACKUP_DATABASE_ENTRY")
        createDatabaseSnapshot(current, converted)
        AndroidSQLiteDriver().open(converted.path).use { copyLegacyBackupTables(it, legacy.absolutePath, legacyVersion) }
        check(readDatabaseVersion(converted) == DATABASE_VERSION) { "Legacy database conversion failed" }
        converted.copyTo(legacy, overwrite = true)
        converted.delete()
    }

    internal fun verifyRestoredDatabaseOpens(): List<SongItem> {
        val restored = getDatabaseBuilder(context).build()
        return try {
            runBlocking {
                restored.dao().eventCount().first()
                restored
                    .dao()
                    .likedSongsByCreateDateAsc()
                    .first()
                    .map { it.toSongItem() }
            }
        } finally {
            restored.close()
        }
    }

    private fun promoteDatabase(
        stagedDb: File,
        currentDb: File,
    ): DatabaseRollback {
        val backupDb = File(currentDb.path + ".restore_backup")
        val backupWal = File(currentDb.path + ".restore_backup-wal")
        val backupShm = File(currentDb.path + ".restore_backup-shm")
        val stagedLiveDb = File(currentDb.path + ".restore_staged")
        listOf(backupDb, backupWal, backupShm).forEach(File::delete)
        stagedLiveDb.delete()
        val hadDatabase = currentDb.exists()
        val hadWal = File(currentDb.path + "-wal").exists()
        val hadShm = File(currentDb.path + "-shm").exists()
        val rollback = DatabaseRollback(currentDb, backupDb, backupWal, backupShm, hadDatabase, hadWal, hadShm)

        stagedDb.copyTo(stagedLiveDb, overwrite = true)
        try {
            if (hadDatabase) check(currentDb.renameTo(backupDb)) { "Failed to preserve current database" }
            moveIfExists(File(currentDb.path + "-wal"), backupWal)
            moveIfExists(File(currentDb.path + "-shm"), backupShm)
            moveAtomically(stagedLiveDb, currentDb)
        } catch (error: Throwable) {
            rollback.rollback(promotionCompleted = currentDb.exists() && backupDb.exists())
            throw error
        }
        return rollback
    }

    private fun moveIfExists(
        source: File,
        destination: File,
    ) {
        if (source.exists()) moveAtomically(source, destination)
    }

    private fun moveAtomically(
        source: File,
        destination: File,
    ) {
        check(source.renameTo(destination)) { "Failed to move ${source.name}" }
    }

    private suspend fun scheduleRestart() =
        withContext(Dispatchers.Main) {
            context.startActivity(
                Intent(context, RestoreRestartActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                },
            )
        }

    private data class DatabaseRollback(
        val current: File,
        val backup: File,
        val backupWal: File,
        val backupShm: File,
        val hadDatabase: Boolean,
        val hadWal: Boolean,
        val hadShm: Boolean,
    ) {
        fun commit() {
            listOf(backup, backupWal, backupShm).forEach(File::delete)
        }

        fun rollback(promotionCompleted: Boolean = true) {
            if (promotionCompleted || !hadDatabase) current.delete()
            if (hadDatabase && backup.exists()) check(backup.renameTo(current)) { "Failed to roll back database" }
            restoreSidecar(File(current.path + "-wal"), backupWal, hadWal, promotionCompleted)
            restoreSidecar(File(current.path + "-shm"), backupShm, hadShm, promotionCompleted)
        }

        private fun restoreSidecar(
            currentSidecar: File,
            backupSidecar: File,
            existed: Boolean,
            promotionCompleted: Boolean,
        ) {
            if (backupSidecar.exists()) {
                currentSidecar.delete()
                check(backupSidecar.renameTo(currentSidecar)) { "Failed to roll back ${currentSidecar.name}" }
            } else if (!existed || promotionCompleted) {
                currentSidecar.delete()
            }
        }
    }

    private fun readDatabaseVersion(file: File): Int = readDatabaseMetadata(file).version

    private fun readDatabaseMetadata(file: File): DatabaseMetadata =
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { database ->
            val integrityCheck =
                database.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                    cursor.moveToFirst() && cursor.getString(0) == "ok"
                }
            check(integrityCheck) { "Backup database failed integrity check" }
            DatabaseMetadata(database.version, database.readRoomIdentityHash())
        }

    private fun readRoomIdentityHash(file: File): String? =
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { database ->
            database.readRoomIdentityHash()
        }

    private fun SQLiteDatabase.readRoomIdentityHash(): String? =
        runCatching {
            rawQuery("SELECT identity_hash FROM room_master_table WHERE id = 42", null).use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()

    private data class DatabaseMetadata(
        val version: Int,
        val identityHash: String?,
    )

    open class RestoreException(
        message: String,
        cause: Throwable? = null,
    ) : Exception(message, cause)

    class IncompatibleBackupException(
        val backupVersion: Int,
        val currentVersion: Int,
    ) : RestoreException("Backup database version $backupVersion is newer than supported version $currentVersion")

    class RestoreFailedException(
        val stage: RestoreStage,
        cause: Throwable,
    ) : RestoreException(cause.message ?: "Restore failed", cause)

    enum class RestoreStage {
        READING_BACKUP,
        READING_SETTINGS,
        VALIDATING_DATABASE,
        CONVERTING_DATABASE,
        STOPPING_APP,
        INSTALLING_DATABASE,
        VERIFYING_DATABASE,
        APPLYING_SETTINGS,
        RESTARTING_APP,
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }
    }
}
