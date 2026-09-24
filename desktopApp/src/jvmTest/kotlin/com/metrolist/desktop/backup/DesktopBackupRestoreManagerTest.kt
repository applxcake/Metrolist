package com.metrolist.desktop.backup

import com.metrolist.shared.backup.BACKUP_DATABASE_ENTRY
import com.metrolist.shared.backup.BACKUP_MANIFEST_ENTRY
import com.metrolist.shared.backup.BackupArchiveLimits
import com.metrolist.shared.backup.BackupManifest
import com.metrolist.shared.backup.BackupPlatform
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.db.getDatabaseBuilder
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.PropertiesSettings
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.sql.DriverManager
import java.util.Properties
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopBackupRestoreManagerTest {
    private lateinit var root: File
    private lateinit var database: File
    private lateinit var restore: File

    @Before
    fun setUp() {
        root = Files.createTempDirectory("metrolist restore 'quoted' ").toFile()
        database = File(root, "data/metrolist.db")
        val sharedMemory = File("/dev/shm").takeIf { it.isDirectory && it.canWrite() }
        restore = Files.createTempDirectory(sharedMemory?.toPath() ?: root.toPath(), "metrolist-restore-").resolve("pending").toFile()
        DesktopBackupRestoreManager.databaseFileOverride = database
        DesktopBackupRestoreManager.restoreDirOverride = restore
    }

    @After
    fun tearDown() {
        DesktopBackupRestoreManager.databaseFileOverride = null
        DesktopBackupRestoreManager.restoreDirOverride = null
        root.deleteRecursively()
        restore.parentFile?.deleteRecursively()
    }

    @Test
    fun buildsDesktopRestartCommandForPackagedAndDevelopmentApps() {
        assertEquals(
            listOf("/tmp/Metrolist.AppImage"),
            desktopRestartCommand(
                appImage = "/tmp/Metrolist.AppImage",
                command = "/usr/bin/java",
                processArguments = listOf("-cp", "old", "Main"),
                jvmArguments = emptyList(),
                classPath = "ignored",
                mainClass = "ignored",
            ),
        )
        assertEquals(
            listOf("/usr/bin/java", "-Xmx2g", "-cp", "app libs", "Main"),
            desktopRestartCommand(
                appImage = null,
                command = "/usr/bin/java",
                processArguments = listOf("-Xmx8g"),
                jvmArguments = listOf("-Xmx2g"),
                classPath = "app libs",
                mainClass = "Main",
            ),
        )
        assertEquals(
            listOf("/opt/metrolist", "--profile", "default profile"),
            desktopRestartCommand(
                appImage = null,
                command = "/opt/metrolist",
                processArguments = listOf("--profile", "default profile"),
                jvmArguments = emptyList(),
                classPath = "ignored",
                mainClass = "ignored",
            ),
        )
    }

    @Test
    fun backupRoundTripsTheLiveLibraryDatabase() =
        runBlocking {
            val initial = getDatabaseBuilder(database).build()
            try {
                initial.dao().upsert(SongEntity(id = "backed-up", title = "Backed-up song"))
            } finally {
                initial.close()
            }
            val archive = File(root, "round-trip.zip")
            DesktopBackupRestoreManager.backup(archive).getOrThrow()

            val changed = getDatabaseBuilder(database).build()
            try {
                changed.dao().upsert(SongEntity(id = "newer", title = "Not in backup"))
            } finally {
                changed.close()
            }
            DesktopBackupRestoreManager.stageRestore(archive).getOrThrow()
            DesktopBackupRestoreManager.applyPendingRestore(Settings(PropertiesSettings(Properties()))) { emptyList() }

            DriverManager.getConnection("jdbc:sqlite:${database.absolutePath}").use { connection ->
                connection.createStatement().use { statement ->
                    statement.executeQuery("SELECT title FROM song WHERE id='backed-up'").use { result ->
                        assertTrue(result.next())
                        assertEquals("Backed-up song", result.getString(1))
                    }
                    statement.executeQuery("SELECT 1 FROM song WHERE id='newer'").use { result -> assertFalse(result.next()) }
                }
            }
        }

    @Test
    fun rejectsCorruptArchiveWithoutChangingTheLiveDatabase() {
        database.parentFile.mkdirs()
        DriverManager.getConnection("jdbc:sqlite:${database.absolutePath}").use { connection ->
            connection.createStatement().use { it.execute("CREATE TABLE retained (value TEXT)") }
        }
        val corrupt = File(root, "corrupt.zip").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }

        assertTrue(DesktopBackupRestoreManager.stageRestore(corrupt).isFailure)
        DriverManager.getConnection("jdbc:sqlite:${database.absolutePath}").use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery("SELECT name FROM sqlite_master WHERE name='retained'").use { assertTrue(it.next()) }
            }
        }
    }

    @Test
    fun rejectsOversizedUnknownArchiveEntries() {
        val oversized = File(root, "oversized.zip")
        ZipOutputStream(oversized.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("unknown.bin"))
            zip.write(ByteArray((BackupArchiveLimits.UNKNOWN_ENTRY_BYTES + 1).toInt()))
            zip.closeEntry()
        }

        assertTrue(DesktopBackupRestoreManager.stageRestore(oversized).isFailure)
        assertFalse(database.exists())
    }

    @Test
    fun rejectsUnsafeArchivePathsWithoutExtractingThem() {
        val unsafe = File(root, "unsafe.zip")
        ZipOutputStream(unsafe.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("../song.db"))
            zip.write(byteArrayOf(1))
            zip.closeEntry()
        }

        assertTrue(DesktopBackupRestoreManager.stageRestore(unsafe).isFailure)
        assertFalse(File(root.parentFile, "song.db").exists())
        assertFalse(database.exists())
    }

    @Test
    fun restoresPermanentAndroidV1SnapshotIntoFreshDesktopDatabase() {
        val archive = File(root, "android-v1.zip")
        writeArchive(archive, androidV1Database())
        val originalSize = archive.length()

        DesktopBackupRestoreManager.stageRestore(archive).getOrThrow()

        assertTrue(database.isFile)
        assertTrue(archive.isFile)
        assertEquals(originalSize, archive.length())
        assertTrue(
            DesktopBackupRestoreManager.applyPendingRestore(Settings(PropertiesSettings(Properties()))) {
                DriverManager.getConnection("jdbc:sqlite:${database.absolutePath}").use { connection ->
                    connection.createStatement().use { statement ->
                        statement.executeQuery("SELECT title FROM song WHERE id='fixture-song'").use { result ->
                            assertTrue(result.next())
                            assertEquals("Fixture song", result.getString(1))
                        }
                        statement
                            .executeQuery(
                                "SELECT position FROM playlist_song_map WHERE playlistId='9' AND songId='fixture-song'",
                            ).use { result ->
                                assertTrue(result.next())
                                assertEquals(0, result.getInt(1))
                            }
                    }
                }
                emptyList()
            },
        )
        assertTrue(archive.isFile)
    }

    @Test
    fun rejectsSchemaZeroWithoutTouchingSourceOrDatabase() {
        val schemaZero = File(root, "schema-zero.db")
        DriverManager.getConnection("jdbc:sqlite:${schemaZero.absolutePath}").use { connection ->
            connection.createStatement().use { statement ->
                statement.execute("CREATE TABLE song (id TEXT PRIMARY KEY, title TEXT NOT NULL)")
            }
        }
        val archive = File(root, "schema-zero.zip")
        writeArchive(archive, schemaZero, databaseVersion = null)

        assertTrue(DesktopBackupRestoreManager.stageRestore(archive).isFailure)
        assertFalse(database.exists())
        assertTrue(archive.isFile)
    }

    @Test
    fun validatesUnsupportedManifestBeforeMaterializingEntries() {
        val archive = File(root, "future.zip")
        writeArchive(
            archive,
            androidV1Database(),
            formatVersion = BackupManifest.CURRENT_FORMAT_VERSION + 1,
        )

        assertTrue(DesktopBackupRestoreManager.stageRestore(archive).isFailure)
        assertFalse(database.exists())
        assertFalse(File(restore, BACKUP_DATABASE_ENTRY).exists())
    }

    @Test
    fun forcedVerificationFailureRollsBackDatabaseAndSettings() {
        val archive = File(root, "android-v1.zip")
        writeArchive(archive, androidV1Database())
        DesktopBackupRestoreManager.stageRestore(archive).getOrThrow()
        DriverManager.getConnection("jdbc:sqlite:${database.absolutePath}").use { connection ->
            connection.createStatement().use { statement ->
                statement.executeUpdate(
                    "INSERT INTO song (id,title,duration,liked,totalPlayTime) VALUES ('current','Current song',0,0,0)",
                )
            }
        }
        val settings =
            Settings(PropertiesSettings(Properties())).apply {
                contentLanguage = "fr"
                innerTubeCookie = "current-cookie"
            }
        val originalSettings = settings.exportBackupSettings()

        assertFailsWith<IllegalStateException> {
            DesktopBackupRestoreManager.applyPendingRestore(settings) { error("forced verification failure") }
        }

        DriverManager.getConnection("jdbc:sqlite:${database.absolutePath}").use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery("SELECT title FROM song WHERE id='current'").use { result ->
                    assertTrue(result.next())
                    assertEquals("Current song", result.getString(1))
                }
            }
        }
        assertEquals(originalSettings, settings.exportBackupSettings())
        assertTrue(archive.isFile)
    }

    private fun androidV1Database(): File =
        File(root, "android-v1-${System.nanoTime()}.db").also { file ->
            val sql = checkNotNull(javaClass.getResource("/backup/android-v1.sql")).readText()
            DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}").use { connection ->
                connection.createStatement().use { statement ->
                    sql
                        .split(';')
                        .map(String::trim)
                        .filter(String::isNotEmpty)
                        .forEach(statement::execute)
                }
            }
        }

    private fun writeArchive(
        archive: File,
        sourceDatabase: File,
        formatVersion: Int = BackupManifest.CURRENT_FORMAT_VERSION,
        databaseVersion: Int? = 1,
    ) {
        ZipOutputStream(archive.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry(BACKUP_MANIFEST_ENTRY))
            zip.write(
                Json
                    .encodeToString(
                        BackupManifest(
                            formatVersion = formatVersion,
                            platform = BackupPlatform.ANDROID,
                            databaseVersion = databaseVersion,
                        ),
                    ).encodeToByteArray(),
            )
            zip.closeEntry()
            zip.putNextEntry(ZipEntry(BACKUP_DATABASE_ENTRY))
            sourceDatabase.inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
        }
    }
}
