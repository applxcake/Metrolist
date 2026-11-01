package com.metrolist.android.backup

import android.net.Uri
import com.metrolist.shared.backup.BACKUP_DATABASE_ENTRY
import com.metrolist.shared.backup.BACKUP_MANIFEST_ENTRY
import com.metrolist.shared.backup.BACKUP_SETTINGS_ENTRY
import com.metrolist.shared.db.getDatabaseBuilder
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34])
class BackupStagingCleanupTest {
    @Test
    fun invalidArchiveRemovesAlreadyExtractedDatabaseAndSettings() =
        runBlocking {
            val context = RuntimeEnvironment.getApplication()
            Settings.replaceSharedForTest(Settings(MapSettings()))
            val database = getDatabaseBuilder(context).build()
            val archive = File(context.cacheDir, "invalid.zip")
            try {
                ZipOutputStream(archive.outputStream()).use { zip ->
                    listOf(
                        BACKUP_DATABASE_ENTRY to "database bytes",
                        BACKUP_SETTINGS_ENTRY to "{}",
                        BACKUP_MANIFEST_ENTRY to "invalid",
                    ).forEach { (name, value) ->
                        zip.putNextEntry(ZipEntry(name))
                        zip.write(value.toByteArray())
                        zip.closeEntry()
                    }
                }
                assertTrue(BackupRestoreManager(context, database).restore(Uri.fromFile(archive)).isFailure)
                assertFalse(File(context.cacheDir, "restore-$BACKUP_DATABASE_ENTRY").exists())
                assertFalse(File(context.cacheDir, "restore-$BACKUP_SETTINGS_ENTRY").exists())
                assertFalse(BackupRestoreManager.hasPendingRestore(context))
            } finally {
                database.close()
                archive.delete()
                context.deleteDatabase("song.db")
                Settings.replaceSharedForTest(null)
            }
        }
}
