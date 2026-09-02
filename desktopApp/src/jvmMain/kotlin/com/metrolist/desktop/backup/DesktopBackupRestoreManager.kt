package com.metrolist.desktop.backup

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.metrolist.shared.backup.BACKUP_DATABASE_ENTRY
import com.metrolist.shared.backup.BACKUP_MANIFEST_ENTRY
import com.metrolist.shared.backup.BACKUP_SETTINGS_ENTRY
import com.metrolist.shared.backup.BackupArchiveLimits
import com.metrolist.shared.backup.BackupManifest
import com.metrolist.shared.backup.BackupPlatform
import com.metrolist.shared.backup.LEGACY_SETTINGS_ENTRY
import com.metrolist.shared.backup.LEGACY_SPEED_DIAL_MAX_ROWS
import com.metrolist.shared.backup.legacySpeedDialIndexExpression
import com.metrolist.shared.backup.legacyTableSourceExpression
import com.metrolist.shared.backup.requireSupportedFormat
import com.metrolist.shared.backup.shouldConvertRestoredDatabase
import com.metrolist.shared.backup.shouldMigrateDatabaseLikes
import com.metrolist.shared.db.DATABASE_VERSION
import com.metrolist.shared.db.getDatabaseBuilder
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.PortableSettings
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.XdgUtils
import com.metrolist.shared.viewmodels.toSongItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermission
import java.sql.Connection
import java.sql.DriverManager
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.system.exitProcess

object DesktopBackupRestoreManager {
    private val json = Json { ignoreUnknownKeys = true }
    private val databaseFile get() = File(XdgUtils.getXdgDataHome(), "metrolist/metrolist.db")
    private val restoreDir get() = File(XdgUtils.getXdgStateHome(), "metrolist/pending-restore")

    fun backup(destination: File): Result<Unit> =
        runCatching {
            ensureCurrentDatabaseExists()
            restoreDir.parentFile.mkdirs()
            val snapshot = File(restoreDir.parentFile, "backup-database.tmp")
            val archive = File(destination.parentFile ?: File("."), ".${destination.name}.tmp")
            snapshot.delete()
            archive.delete()
            try {
                snapshotDatabase(databaseFile, snapshot)
                ZipOutputStream(archive.outputStream().buffered()).use { zip ->
                    zip.putNextEntry(ZipEntry(BACKUP_MANIFEST_ENTRY))
                    zip.write(
                        json
                            .encodeToString(
                                BackupManifest.serializer(),
                                BackupManifest(BackupManifest.CURRENT_FORMAT_VERSION, BackupPlatform.DESKTOP, DATABASE_VERSION),
                            ).toByteArray(),
                    )
                    zip.closeEntry()
                    zip.putNextEntry(ZipEntry(BACKUP_SETTINGS_ENTRY))
                    zip.write(json.encodeToString(PortableSettings.serializer(), Settings.shared.exportPortableSettings()).toByteArray())
                    zip.closeEntry()
                    zip.putNextEntry(ZipEntry(BACKUP_DATABASE_ENTRY))
                    snapshot.inputStream().buffered().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
                restrictToOwner(archive, directory = false)
                atomicMove(archive, destination)
            } finally {
                snapshot.delete()
                archive.delete()
            }
        }

    fun stageRestore(source: File): Result<Unit> =
        runCatching {
            restoreDir.deleteRecursively()
            check(restoreDir.mkdirs()) { "Could not create restore staging directory" }
            restrictToOwner(restoreDir, directory = true)
            var foundData = false
            var foundLegacySettings = false
            var manifest: BackupManifest? = null
            var entryCount = 0
            var extractedBytes = 0L
            ZipInputStream(source.inputStream().buffered()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    check(++entryCount <= BackupArchiveLimits.ENTRY_COUNT) { "Backup contains too many entries" }
                    val destination =
                        when (entry.name) {
                            BACKUP_DATABASE_ENTRY -> File(restoreDir, BACKUP_DATABASE_ENTRY)
                            BACKUP_SETTINGS_ENTRY -> File(restoreDir, BACKUP_SETTINGS_ENTRY)
                            LEGACY_SETTINGS_ENTRY -> File(restoreDir, LEGACY_SETTINGS_ENTRY).also { foundLegacySettings = true }
                            else -> null
                        }
                    if (entry.name == BACKUP_MANIFEST_ENTRY) {
                        check(manifest == null) { "Backup contains duplicate manifests" }
                        val bytes = zip.readLimited(BackupArchiveLimits.MANIFEST_BYTES)
                        extractedBytes += bytes.size
                        manifest = json.decodeFromString(BackupManifest.serializer(), bytes.decodeToString())
                    } else if (destination != null) {
                        check(!destination.exists()) { "Backup contains duplicate ${entry.name}" }
                        val limit =
                            if (entry.name == BACKUP_DATABASE_ENTRY) {
                                BackupArchiveLimits.DATABASE_BYTES
                            } else {
                                BackupArchiveLimits.SETTINGS_BYTES
                            }
                        extractedBytes += destination.outputStream().buffered().use { zip.copyTo(it, limit) }
                        restrictToOwner(destination, directory = false)
                        foundData = true
                    } else if (entry.name == "$BACKUP_DATABASE_ENTRY-wal" || entry.name == "$BACKUP_DATABASE_ENTRY-shm") {
                        extractedBytes += zip.discard(BackupArchiveLimits.DATABASE_BYTES)
                    } else {
                        extractedBytes += zip.discard(BackupArchiveLimits.UNKNOWN_ENTRY_BYTES)
                    }
                    check(extractedBytes <= BackupArchiveLimits.TOTAL_UNCOMPRESSED_BYTES) { "Backup is too large" }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
            check(foundData) { "Backup does not contain Metrolist data" }
            manifest?.requireSupportedFormat()
            val portableSettings = File(restoreDir, BACKUP_SETTINGS_ENTRY).takeIf(File::exists)
            portableSettings?.let {
                json.decodeFromString(PortableSettings.serializer(), it.readText()).also(Settings.shared::validatePortableSettings)
            }
            if (foundLegacySettings && portableSettings == null) {
                val portable = readLegacySettings(File(restoreDir, LEGACY_SETTINGS_ENTRY))
                File(restoreDir, BACKUP_SETTINGS_ENTRY).writeText(json.encodeToString(PortableSettings.serializer(), portable))
                restrictToOwner(File(restoreDir, BACKUP_SETTINGS_ENTRY), directory = false)
            }
            File(restoreDir, LEGACY_SETTINGS_ENTRY).delete()
            File(restoreDir, BACKUP_DATABASE_ENTRY).takeIf(File::exists)?.let { staged ->
                val version = validateDatabase(staged)
                ensureCurrentDatabaseExists()
                val requiresConversion =
                    shouldConvertRestoredDatabase(
                        backupVersion = version,
                        backupIdentityHash = databaseIdentityHash(staged),
                        currentVersion = DATABASE_VERSION,
                        currentIdentityHash = databaseIdentityHash(databaseFile),
                    )
                if (requiresConversion) convertLegacyDatabase(staged)
            }
            File(restoreDir, MARKER).writeText("1")
            restrictToOwner(File(restoreDir, MARKER), directory = false)
        }.onFailure { restoreDir.deleteRecursively() }

    fun applyPendingRestore(settings: Settings): Boolean {
        if (!File(restoreDir, MARKER).exists()) return false
        val restoredSettings =
            File(restoreDir, BACKUP_SETTINGS_ENTRY).takeIf(File::exists)?.let {
                json.decodeFromString(PortableSettings.serializer(), it.readText())
            }
        val migrateDatabaseLikes =
            shouldMigrateDatabaseLikes(restoredSettings?.entries?.mapTo(mutableSetOf()) { it.key })
        val previousSettings = settings.exportPortableSettings()
        val previousDatabase = File(databaseFile.path + ".restore-backup")
        val previousWal = File(databaseFile.path + ".restore-backup-wal")
        val previousShm = File(databaseFile.path + ".restore-backup-shm")
        val hadDatabase = databaseFile.exists()
        val hadWal = File(databaseFile.path + "-wal").exists()
        val hadShm = File(databaseFile.path + "-shm").exists()
        var databasePreserved = false
        var databasePromoted = false
        var databaseLikedSongs = emptyList<SongItem>()
        try {
            File(restoreDir, BACKUP_DATABASE_ENTRY).takeIf(File::exists)?.let { staged ->
                databaseFile.parentFile.mkdirs()
                listOf(previousDatabase, previousWal, previousShm).forEach(File::delete)
                if (hadDatabase) {
                    check(databaseFile.renameTo(previousDatabase)) { "Could not preserve current database" }
                    databasePreserved = true
                }
                moveIfExists(File(databaseFile.path + "-wal"), previousWal)
                moveIfExists(File(databaseFile.path + "-shm"), previousShm)
                if (!staged.renameTo(databaseFile)) {
                    error("Could not install restored database")
                }
                databasePromoted = true
                val verifiedLikes = verifyRestoredDatabaseOpens()
                if (migrateDatabaseLikes) databaseLikedSongs = verifiedLikes
            }
            restoredSettings?.let(settings::importPortableSettings)
            if (databasePromoted && migrateDatabaseLikes) {
                settings.likedSongsJson = json.encodeToString(databaseLikedSongs)
                settings.likedSongIds = databaseLikedSongs.joinToString(",") { it.id }
            }
            restoreDir.deleteRecursively()
            listOf(previousDatabase, previousWal, previousShm).forEach(File::delete)
            return true
        } catch (error: Throwable) {
            if (databasePromoted || databasePreserved) {
                runCatching {
                    restoreDatabaseFiles(previousDatabase, previousWal, previousShm, hadDatabase, hadWal, hadShm, databasePromoted)
                }.onFailure(error::addSuppressed)
            }
            runCatching { settings.importPortableSettings(previousSettings) }
            restoreDir.deleteRecursively()
            throw error
        }
    }

    fun restart(): Result<Unit> =
        runCatching {
            val info = ProcessHandle.current().info()
            val command =
                System.getenv("APPIMAGE")?.takeIf(String::isNotBlank)
                    ?: info.command().orElse(null)
                    ?: error("Current application command is unavailable")
            val arguments = info.arguments().orElse(emptyArray())
            val appCommand = listOf(command) + arguments
            val process =
                if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
                    ProcessBuilder(listOf("cmd", "/c", "ping -n 2 127.0.0.1 >nul & start \"\"", command) + arguments)
                } else {
                    ProcessBuilder(
                        listOf(
                            "sh",
                            "-c",
                            $$"while kill -0 \"$1\" 2>/dev/null; do sleep 0.1; done; shift; exec \"$@\"",
                            "metrolist-restart",
                            ProcessHandle.current().pid().toString(),
                        ) +
                            appCommand,
                    )
                }
            process.inheritIO().start()
            exitProcess(0)
        }

    private fun snapshotDatabase(
        source: File,
        destination: File,
    ) {
        destination.delete()
        DriverManager.getConnection("jdbc:sqlite:${source.absolutePath}").use { connection ->
            connection.createStatement().use { it.execute("VACUUM main INTO '${destination.absolutePath.sqliteLiteral()}'") }
        }
        validateDatabase(destination)
    }

    private fun validateDatabase(file: File): Int {
        DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}?mode=ro").use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery("PRAGMA integrity_check").use { result ->
                    check(result.next() && result.getString(1) == "ok") { "Backup database failed integrity check" }
                }
                statement.executeQuery("PRAGMA user_version").use { result ->
                    check(result.next()) { "Backup database version is unavailable" }
                    return result.getInt(1).also { version ->
                        check(version in 1..DATABASE_VERSION) { "Backup database version $version is not supported" }
                    }
                }
            }
        }
    }

    private fun databaseIdentityHash(file: File): String? =
        DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}?mode=ro").use { connection ->
            runCatching {
                connection.createStatement().use { statement ->
                    statement.executeQuery("SELECT identity_hash FROM room_master_table WHERE id = 42").use { result ->
                        if (result.next()) result.getString(1) else null
                    }
                }
            }.getOrNull()
        }

    private fun ensureCurrentDatabaseExists() {
        if (!databaseFile.exists()) getDatabaseBuilder().build().close()
    }

    private fun convertLegacyDatabase(legacy: File) {
        val legacyVersion = validateDatabase(legacy)
        ensureCurrentDatabaseExists()
        val converted = File(restoreDir, "converted-$BACKUP_DATABASE_ENTRY")
        snapshotDatabase(databaseFile, converted)
        DriverManager.getConnection("jdbc:sqlite:${converted.absolutePath}").use { connection ->
            connection.createStatement().use { statement ->
                statement.execute("PRAGMA foreign_keys = OFF")
                statement.execute("ATTACH DATABASE '${legacy.absolutePath.sqliteLiteral()}' AS legacy")
                connection.autoCommit = false
                try {
                    val tables =
                        statement
                            .executeQuery(
                                "SELECT name FROM main.sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name NOT IN ('room_master_table','android_metadata')",
                            ).use { result -> buildList { while (result.next()) add(result.getString(1)) } }
                    tables.forEach { table ->
                        statement.executeUpdate("DELETE FROM main.${table.sqlIdentifier()}")
                        if (legacyVersion == 1 && table in VERSION_ONE_EXPLICIT_TABLES) return@forEach
                        val sourceTable =
                            when {
                                tableExists(connection, table) -> table
                                table == "speed_dial" && tableExists(connection, "speed_dial_item") -> "speed_dial_item"
                                else -> null
                            } ?: return@forEach
                        val legacyColumns = tableColumns(connection, "legacy", sourceTable)
                        val columns = tableColumns(connection, "main", table).intersect(legacyColumns).toMutableSet()
                        val needsSpeedDialIndex = table == "speed_dial" && "index" !in legacyColumns
                        if (needsSpeedDialIndex) {
                            val rowCount =
                                statement.executeQuery("SELECT COUNT(*) FROM legacy.${sourceTable.sqlIdentifier()}").use {
                                    check(it.next())
                                    it.getLong(1)
                                }
                            check(rowCount <= LEGACY_SPEED_DIAL_MAX_ROWS) { "Legacy speed dial contains too many rows" }
                        }
                        val needsCachedAudioKind = table == "cached_audio" && "kind" !in legacyColumns
                        if (needsSpeedDialIndex) columns.remove("index")
                        val suppliedColumns =
                            buildSet {
                                if (needsSpeedDialIndex) add("index")
                                if (needsCachedAudioKind) add("kind")
                            }
                        val missingRequired = requiredColumns(connection, table) - legacyColumns - suppliedColumns
                        check(missingRequired.isEmpty()) {
                            "Legacy $table data is missing required columns: ${missingRequired.joinToString()}"
                        }
                        if (columns.isNotEmpty() || suppliedColumns.isNotEmpty()) {
                            val sqlColumns = columns.joinToString(",") { it.sqlIdentifier() }
                            val targetColumns =
                                buildList {
                                    if (sqlColumns.isNotEmpty()) add(sqlColumns)
                                    if (needsSpeedDialIndex) add("\"index\"")
                                    if (needsCachedAudioKind) add("\"kind\"")
                                }.joinToString(",")
                            val sourceColumns =
                                buildList {
                                    if (sqlColumns.isNotEmpty()) add(sqlColumns)
                                    if (needsSpeedDialIndex) add(legacySpeedDialIndexExpression(sourceTable))
                                    if (needsCachedAudioKind) add("'CACHE'")
                                }.joinToString(",")
                            val sourceTableSql = legacyTableSourceExpression(sourceTable, needsSpeedDialIndex)
                            statement.executeUpdate(
                                "INSERT INTO main.${table.sqlIdentifier()} ($targetColumns) " +
                                    "SELECT $sourceColumns FROM $sourceTableSql",
                            )
                        }
                    }
                    if (legacyVersion == 1) importVersionOne(statement)
                    check(statement.executeQuery("PRAGMA foreign_key_check").use { !it.next() }) {
                        "Legacy database contains invalid relationships"
                    }
                    connection.commit()
                } catch (error: Throwable) {
                    connection.rollback()
                    throw error
                } finally {
                    connection.autoCommit = true
                }
                statement.execute("DETACH DATABASE legacy")
            }
        }
        check(validateDatabase(converted) == DATABASE_VERSION) { "Legacy database conversion failed" }
        Files.move(converted.toPath(), legacy.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }

    private fun importVersionOne(statement: java.sql.Statement) {
        statement.executeUpdate(
            """
            INSERT INTO main.song (id,title,duration,liked,totalPlayTime,inLibrary,isDownloaded)
            SELECT id,title,duration,liked,0,create_date,CASE WHEN download_state != 0 THEN 1 ELSE 0 END FROM legacy.song
            """.trimIndent(),
        )
        statement.executeUpdate("INSERT INTO main.artist (id,name,lastUpdateTime) SELECT CAST(id AS TEXT),name,0 FROM legacy.artist")
        statement.executeUpdate("INSERT INTO main.playlist (id,name) SELECT CAST(playlistId AS TEXT),name FROM legacy.playlist")
        statement.executeUpdate(
            "INSERT INTO main.song_artist_map (songId,artistId,position) SELECT id,CAST(artistId AS TEXT),0 FROM legacy.song WHERE artistId IS NOT NULL",
        )
        statement.executeUpdate(
            """
            INSERT INTO main.playlist_song_map (id,playlistId,songId,position)
            SELECT id,CAST(playlistId AS TEXT),songId,idInPlaylist FROM legacy.playlist_song
            """.trimIndent(),
        )
    }

    private fun tableExists(
        connection: Connection,
        table: String,
    ): Boolean =
        connection.prepareStatement("SELECT 1 FROM legacy.sqlite_master WHERE type='table' AND name=?").use { statement ->
            statement.setString(1, table)
            statement.executeQuery().use { it.next() }
        }

    private fun tableColumns(
        connection: Connection,
        schema: String,
        table: String,
    ): LinkedHashSet<String> =
        connection.createStatement().use { statement ->
            statement.executeQuery("PRAGMA $schema.table_info(${table.sqlIdentifier()})").use { result ->
                buildList { while (result.next()) add(result.getString("name")) }.toCollection(linkedSetOf())
            }
        }

    private fun requiredColumns(
        connection: Connection,
        table: String,
    ): Set<String> =
        connection.createStatement().use { statement ->
            statement.executeQuery("PRAGMA main.table_info(${table.sqlIdentifier()})").use { result ->
                buildSet {
                    while (result.next()) {
                        if (result.getInt("notnull") != 0 && result.getString("dflt_value") == null) add(result.getString("name"))
                    }
                }
            }
        }

    private fun readLegacySettings(file: File): PortableSettings {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        return try {
            val store = PreferenceDataStoreFactory.create(scope = scope) { file }
            val values =
                runBlocking {
                    store.data
                        .first()
                        .asMap()
                        .mapKeys { it.key.name }
                }
            Settings.shared.portableSettingsFromLegacy(values).also(Settings.shared::validatePortableSettings)
        } finally {
            scope.cancel()
        }
    }

    private fun verifyRestoredDatabaseOpens(): List<SongItem> {
        val database = getDatabaseBuilder().build()
        return try {
            runBlocking {
                database.dao().eventCount().first()
                database
                    .dao()
                    .likedSongsByCreateDateAsc()
                    .first()
                    .map { it.toSongItem() }
            }
        } finally {
            database.close()
        }
    }

    private fun restoreDatabaseFiles(
        database: File,
        wal: File,
        shm: File,
        hadDatabase: Boolean,
        hadWal: Boolean,
        hadShm: Boolean,
        promoted: Boolean,
    ) {
        if (promoted || !hadDatabase) databaseFile.delete()
        if (hadDatabase && database.exists()) check(database.renameTo(databaseFile)) { "Could not roll back database" }
        restoreSidecar(File(databaseFile.path + "-wal"), wal, hadWal, promoted)
        restoreSidecar(File(databaseFile.path + "-shm"), shm, hadShm, promoted)
    }

    private fun restoreSidecar(
        current: File,
        backup: File,
        existed: Boolean,
        promoted: Boolean,
    ) {
        if (backup.exists()) {
            current.delete()
            check(backup.renameTo(current)) { "Could not roll back ${current.name}" }
        } else if (!existed || promoted) {
            current.delete()
        }
    }

    private fun moveIfExists(
        source: File,
        destination: File,
    ) {
        if (source.exists()) check(source.renameTo(destination)) { "Could not move ${source.name}" }
    }

    private fun java.io.InputStream.copyTo(
        output: java.io.OutputStream,
        limit: Long,
    ): Long {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = read(buffer)
            if (read < 0) break
            total += read
            check(total <= limit) { "Backup entry is too large" }
            output.write(buffer, 0, read)
        }
        return total
    }

    private fun java.io.InputStream.readLimited(limit: Long): ByteArray =
        java.io.ByteArrayOutputStream().use { output ->
            copyTo(output, limit)
            output.toByteArray()
        }

    private fun java.io.InputStream.discard(limit: Long): Long =
        copyTo(
            object : java.io.OutputStream() {
                override fun write(value: Int) = Unit
            },
            limit,
        )

    private fun atomicMove(
        source: File,
        destination: File,
    ) {
        try {
            Files.move(source.toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(source.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun restrictToOwner(
        file: File,
        directory: Boolean,
    ) {
        runCatching {
            Files.setPosixFilePermissions(
                file.toPath(),
                if (directory) {
                    setOf(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE, PosixFilePermission.OWNER_EXECUTE)
                } else {
                    setOf(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE)
                },
            )
        }
    }

    private fun String.sqliteLiteral(): String = replace("'", "''")

    private fun String.sqlIdentifier(): String = "\"${replace("\"", "\"\"")}\""

    private const val MARKER = "ready"
    private val VERSION_ONE_EXPLICIT_TABLES =
        setOf("song", "artist", "playlist", "song_artist_map", "playlist_song_map")
}
