package com.metrolist.desktop.backup

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.metrolist.desktop.history.HistoryRepository
import com.metrolist.shared.backup.BACKUP_DATABASE_ENTRY
import com.metrolist.shared.backup.BACKUP_MANIFEST_ENTRY
import com.metrolist.shared.backup.BACKUP_SETTINGS_ENTRY
import com.metrolist.shared.backup.BackupArchiveLimits
import com.metrolist.shared.backup.BackupManifest
import com.metrolist.shared.backup.BackupPlatform
import com.metrolist.shared.backup.LEGACY_SETTINGS_ENTRY
import com.metrolist.shared.backup.LEGACY_SPEED_DIAL_MAX_ROWS
import com.metrolist.shared.backup.legacyBackupDataMigrations
import com.metrolist.shared.backup.legacySpeedDialIndexExpression
import com.metrolist.shared.backup.legacyTableSourceExpression
import com.metrolist.shared.backup.requireSupportedBackupDatabaseTables
import com.metrolist.shared.backup.requireSupportedBackupDatabaseVersion
import com.metrolist.shared.backup.requireSupportedFormat
import com.metrolist.shared.backup.shouldConvertRestoredDatabase
import com.metrolist.shared.backup.shouldMigrateDatabaseLikes
import com.metrolist.shared.db.DATABASE_VERSION
import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.db.getDatabaseBuilder
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.PortableSettings
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.XdgUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.sqlite.SQLiteConfig
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.lang.management.ManagementFactory
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermission
import java.sql.Connection
import java.sql.DriverManager
import java.sql.Statement
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.system.exitProcess

object DesktopBackupRestoreManager {
    private val json = Json { ignoreUnknownKeys = true }
    internal var databaseFileOverride: File? = null
    internal var restoreDirOverride: File? = null
    private val databaseFile get() = databaseFileOverride ?: File(XdgUtils.getXdgDataHome(), "metrolist/metrolist.db")
    private val restoreDir get() = restoreDirOverride ?: File(XdgUtils.getXdgStateHome(), "metrolist/pending-restore")

    fun backup(destination: File): Result<Unit> =
        runCatching {
            ensureCurrentDatabaseExists()
            if (databaseFileOverride == null) HistoryRepository.initialize()
            check(
                destination.absoluteFile.parentFile?.let { it.mkdirs() || it.isDirectory } != false,
            ) { "Could not create backup directory" }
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
                    zip.write(json.encodeToString(PortableSettings.serializer(), Settings.shared.exportBackupSettings()).toByteArray())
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
            val manifest = preflightManifest(source)
            restoreDir.parentFile?.let { check(it.mkdirs() || it.isDirectory) { "Could not create restore directory" } }
            restoreDir.deleteRecursively()
            check(restoreDir.mkdirs() || restoreDir.isDirectory) { "Could not create restore staging directory" }
            restrictToOwner(restoreDir, directory = true)
            var foundData = false
            var foundLegacySettings = false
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
                        extractedBytes += zip.discard(BackupArchiveLimits.MANIFEST_BYTES)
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
                manifest?.databaseVersion?.let { declared ->
                    check(declared == version) { "Backup database version does not match its manifest" }
                }
                ensureCurrentDatabaseExists()
                val requiresConversion =
                    shouldConvertRestoredDatabase(
                        backupVersion = version,
                        backupIdentityHash = databaseIdentityHash(staged),
                        currentVersion = DATABASE_VERSION,
                        currentIdentityHash = databaseIdentityHash(databaseFile),
                    )
                if (requiresConversion) convertLegacyDatabase(staged)
                // A restored archive is authoritative, even if recovery files at this device's paths differ.
                DriverManager.getConnection("jdbc:sqlite:${staged.absolutePath}").use { connection ->
                    connection.createStatement().use {
                        it.execute("INSERT OR REPLACE INTO history_import_policy (id, enabled) VALUES (1, 0)")
                    }
                }
            }
            File(restoreDir, MARKER).writeText("1")
            restrictToOwner(File(restoreDir, MARKER), directory = false)
        }.onFailure { restoreDir.deleteRecursively() }

    fun applyPendingRestore(settings: Settings): Boolean = applyPendingRestore(settings, ::verifyRestoredDatabaseOpens)

    internal fun applyPendingRestore(
        settings: Settings,
        verifyRestored: () -> List<SongItem>,
    ): Boolean {
        if (!File(restoreDir, MARKER).exists()) return false
        val restoredSettings =
            File(restoreDir, BACKUP_SETTINGS_ENTRY).takeIf(File::exists)?.let {
                json.decodeFromString(PortableSettings.serializer(), it.readText())
            }
        val migrateDatabaseLikes =
            shouldMigrateDatabaseLikes(restoredSettings?.entries?.mapTo(mutableSetOf()) { it.key })
        val previousSettings = settings.exportBackupSettings()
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
                    Files.move(databaseFile.toPath(), previousDatabase.toPath(), StandardCopyOption.REPLACE_EXISTING)
                    databasePreserved = true
                }
                moveIfExists(File(databaseFile.path + "-wal"), previousWal)
                moveIfExists(File(databaseFile.path + "-shm"), previousShm)
                val stagedLiveDatabase = File(databaseFile.path + ".restore-staged")
                Files.deleteIfExists(stagedLiveDatabase.toPath())
                Files.copy(staged.toPath(), stagedLiveDatabase.toPath(), StandardCopyOption.REPLACE_EXISTING)
                atomicMove(stagedLiveDatabase, databaseFile)
                databasePromoted = true
                val verifiedLikes = verifyRestored()
                if (migrateDatabaseLikes) databaseLikedSongs = verifiedLikes
            }
            restoredSettings?.let(settings::importBackupSettings)
            if (databasePromoted && migrateDatabaseLikes) {
                settings.likedSongsJson = json.encodeToString(databaseLikedSongs)
                settings.likedSongIds = databaseLikedSongs.joinToString(",") { it.id }
            }
            restoreDir.deleteRecursively()
            File(databaseFile.path + ".restore-staged").delete()
            listOf(previousDatabase, previousWal, previousShm).forEach(File::delete)
            return true
        } catch (error: Throwable) {
            if (databasePromoted || databasePreserved) {
                runCatching {
                    restoreDatabaseFiles(previousDatabase, previousWal, previousShm, hadDatabase, hadWal, hadShm, databasePromoted)
                }.onFailure(error::addSuppressed)
            }
            runCatching { settings.importBackupSettings(previousSettings) }.onFailure(error::addSuppressed)
            File(databaseFile.path + ".restore-staged").delete()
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
            val appCommand =
                desktopRestartCommand(
                    appImage = System.getenv("APPIMAGE"),
                    command = command,
                    processArguments = info.arguments().orElse(null)?.toList(),
                    jvmArguments = ManagementFactory.getRuntimeMXBean().inputArguments,
                    classPath = System.getProperty("java.class.path"),
                    mainClass = System.getProperty("sun.java.command").substringBefore(' '),
                )
            val process =
                if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
                    ProcessBuilder(listOf("cmd", "/c", "ping -n 2 127.0.0.1 >nul & start \"\"") + appCommand)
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

    private fun preflightManifest(source: File): BackupManifest? =
        ZipFile(source).use { zip ->
            val entries = zip.entries().asSequence().toList()
            check(entries.size <= BackupArchiveLimits.ENTRY_COUNT) { "Backup contains too many entries" }
            val manifests = entries.filter { it.name == BACKUP_MANIFEST_ENTRY }
            check(manifests.size <= 1) { "Backup contains duplicate manifests" }
            manifests.singleOrNull()?.let { entry ->
                json
                    .decodeFromString(
                        BackupManifest.serializer(),
                        zip.getInputStream(entry).readLimited(BackupArchiveLimits.MANIFEST_BYTES).decodeToString(),
                    ).also { manifest ->
                        manifest.requireSupportedFormat()
                        manifest.databaseVersion?.let { version ->
                            requireSupportedBackupDatabaseVersion(version, DATABASE_VERSION)
                        }
                    }
            }
        }

    private fun snapshotDatabase(
        source: File,
        destination: File,
    ) {
        check(source.isFile) { "Database file does not exist" }
        check(destination.parentFile?.let { it.mkdirs() || it.isDirectory } != false) { "Could not create database snapshot directory" }
        Files.deleteIfExists(destination.toPath())
        val sourcePath = source.canonicalFile
        val destinationPath = destination.canonicalFile
        DriverManager.getConnection("jdbc:sqlite:${sourcePath.path}").use { connection ->
            connection.createStatement().use { it.execute("VACUUM main INTO '${destinationPath.path.sqliteLiteral()}'") }
        }
        validateDatabase(destinationPath)
    }

    private fun validateDatabase(file: File): Int {
        readOnlyConnection(file).use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery("PRAGMA integrity_check").use { result ->
                    check(result.next() && result.getString(1) == "ok") { "Backup database failed integrity check" }
                }
                check(tableColumns(connection, "main", "song").containsAll(setOf("id", "title"))) {
                    "Backup database schema is not supported"
                }
                statement.executeQuery("PRAGMA user_version").use { result ->
                    check(result.next()) { "Backup database version is unavailable" }
                    val version = result.getInt(1)
                    requireSupportedBackupDatabaseVersion(version, DATABASE_VERSION)
                    return version
                }
            }
        }
    }

    private fun databaseIdentityHash(file: File): String? =
        readOnlyConnection(file).use { connection ->
            runCatching {
                connection.createStatement().use { statement ->
                    statement.executeQuery("SELECT identity_hash FROM room_master_table WHERE id = 42").use { result ->
                        if (result.next()) result.getString(1) else null
                    }
                }
            }.getOrNull()
        }

    private fun readOnlyConnection(file: File): Connection {
        check(file.isFile) { "Database file does not exist" }
        val uri = file.canonicalFile.toURI().toASCIIString()
        return SQLiteConfig().apply { setReadOnly(true) }.createConnection("jdbc:sqlite:$uri?mode=ro&immutable=1")
    }

    private fun ensureCurrentDatabaseExists() {
        databaseFile.parentFile?.let { check(it.mkdirs() || it.isDirectory) { "Could not create database directory" } }
        if (!databaseFile.exists()) {
            val database = getDatabaseBuilder(databaseFile).build()
            try {
                runBlocking { database.dao().allSongs().first() }
            } finally {
                database.close()
            }
        }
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
                    val legacyTables =
                        statement
                            .executeQuery(
                                "SELECT name FROM legacy.sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' " +
                                    "AND name NOT IN ('room_master_table','android_metadata')",
                            ).use { result -> buildSet { while (result.next()) add(result.getString(1)) } }
                    requireSupportedBackupDatabaseTables(legacyVersion, legacyTables)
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
                    legacyBackupDataMigrations(legacyVersion).forEach { statement.execute(it) }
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

    private fun importVersionOne(statement: Statement) {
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
            statement.executeQuery("PRAGMA $schema.table_info('${table.replace("'", "''")}')").use { result ->
                buildList { while (result.next()) add(result.getString("name")) }.toCollection(linkedSetOf())
            }
        }

    private fun requiredColumns(
        connection: Connection,
        table: String,
    ): Set<String> =
        connection.createStatement().use { statement ->
            statement.executeQuery("PRAGMA main.table_info('${table.replace("'", "''")}')").use { result ->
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
        val database = getDatabaseBuilder(databaseFile).build()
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
        if (promoted || !hadDatabase) Files.deleteIfExists(databaseFile.toPath())
        if (hadDatabase && database.exists()) {
            Files.move(database.toPath(), databaseFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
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
            Files.deleteIfExists(current.toPath())
            Files.move(backup.toPath(), current.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } else if (!existed || promoted) {
            Files.deleteIfExists(current.toPath())
        }
    }

    private fun moveIfExists(
        source: File,
        destination: File,
    ) {
        if (source.exists()) {
            Files.move(source.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun InputStream.copyTo(
        output: OutputStream,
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

    private fun InputStream.readLimited(limit: Long): ByteArray =
        ByteArrayOutputStream().use { output ->
            copyTo(output, limit)
            output.toByteArray()
        }

    private fun InputStream.discard(limit: Long): Long =
        copyTo(
            object : OutputStream() {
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
        } catch (_: FileAlreadyExistsException) {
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

internal fun desktopRestartCommand(
    appImage: String?,
    command: String,
    processArguments: List<String>?,
    jvmArguments: List<String>,
    classPath: String,
    mainClass: String,
): List<String> {
    if (!appImage.isNullOrBlank()) return listOf(appImage)
    if (!File(command).nameWithoutExtension.equals("java", ignoreCase = true)) {
        return listOf(command) + processArguments.orEmpty()
    }
    if (processArguments?.contains(mainClass) == true) return listOf(command) + processArguments
    require(classPath.isNotBlank() && mainClass.isNotBlank()) { "Cannot determine desktop restart command" }
    return listOf(command) + jvmArguments + listOf("-cp", classPath, mainClass)
}
