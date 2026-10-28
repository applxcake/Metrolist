@file:OptIn(ExperimentalForeignApi::class, ExperimentalCoroutinesApi::class)

package com.metrolist.shared.backup

import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.db.getIosDatabaseBuilder
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okio.FileSystem
import okio.Path.Companion.toPath
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import com.russhwolf.settings.Settings as SettingsStore

class IosBackupRestoreManagerTest {
    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun successfulRestoreAndSettingsFailureKeepDatabaseAndPreferencesTogether() =
        runTest {
            // Restore closes and reopens the database on Main, which runTest blocks on iOS.
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            val directory = "${NSTemporaryDirectory()}restore-${NSUUID().UUIDString}".toPath()
            val fs = FileSystem.SYSTEM
            fs.createDirectories(directory)
            val path = (directory / "library.db").toString()
            val archive = (directory / "backup.zip").toString()
            val values = MapSettings()
            var rejectImport = false
            val settings =
                Settings(
                    object : SettingsStore by values {
                        override fun putFloat(
                            key: String,
                            value: Float,
                        ) {
                            if (rejectImport) {
                                rejectImport = false
                                error("Settings write failed")
                            }
                            values.putFloat(key, value)
                        }
                    },
                )
            val manager = IosBackupRestoreManager(path, settings)

            suspend fun writeSong(id: String) {
                val db = getIosDatabaseBuilder(path).build()
                try {
                    db.dao().upsert(SongEntity(id = id, title = id))
                } finally {
                    db.close()
                }
            }

            suspend fun hasSong(id: String): Boolean {
                val db = getIosDatabaseBuilder(path).build()
                return try {
                    db.dao().getSongById(id) != null
                } finally {
                    db.close()
                }
            }
            try {
                settings.volume = 0.25f
                writeSong("backup")
                manager.backup(archive).getOrThrow()
                settings.volume = 0.75f
                writeSong("current")
                for (failClose in listOf(true, false)) {
                    var reopenedAfterFailure = false
                    val failed =
                        manager.restore(archive, closeDatabase = {
                            if (failClose) error("Database close failed")
                            fs.list(directory).filter { it.name.startsWith("library.db.restore-staged-") }.forEach { fs.delete(it) }
                        }, reopenDatabase = { reopenedAfterFailure = true })
                    assertTrue(failed.isFailure)
                    assertTrue(reopenedAfterFailure)
                    assertTrue(hasSong("current"))
                    assertEquals(0.75f, settings.volume)
                }
                rejectImport = true
                var reopened = false
                assertTrue(manager.restore(archive, closeDatabase = {}, reopenDatabase = { reopened = true }).isFailure)
                assertTrue(reopened)
                assertTrue(hasSong("current"))
                assertEquals(0.75f, settings.volume)
                manager.restore(archive, closeDatabase = {}, reopenDatabase = {}).getOrThrow()
                assertTrue(hasSong("backup"))
                assertFalse(hasSong("current"))
                assertEquals(0.25f, settings.volume)
                assertFalse(fs.exists("$path.restore-state".toPath()))
            } finally {
                fs.deleteRecursively(directory)
            }
        }

    @Test
    fun interruptedPromotionRollsBackOnStartupAndRecoveryIsRepeatable() {
        val directory = "${NSTemporaryDirectory()}recovery-${NSUUID().UUIDString}".toPath()
        val fs = FileSystem.SYSTEM
        fs.createDirectories(directory)
        val path = (directory / "library.db").toString()
        val values = MapSettings()
        var failRecovery = false
        val settings =
            Settings(
                object : SettingsStore by values {
                    override fun putFloat(
                        key: String,
                        value: Float,
                    ) {
                        if (failRecovery) error("Recovery interrupted")
                        values.putFloat(key, value)
                    }
                },
            )
        val manager = IosBackupRestoreManager(path, settings)
        try {
            settings.volume = 0.3f
            fs.write("$path.restore-rollback".toPath()) { writeUtf8("previous database") }
            manager.prepareRestoreRecovery(settings.exportBackupSettings(), hasDatabase = true, hadDatabase = true)
            fs.write(path.toPath()) { writeUtf8("restored database") }
            settings.volume = 0.9f
            failRecovery = true
            assertFailsWith<IllegalStateException> { manager.recoverInterruptedRestore() }
            assertTrue(fs.exists("$path.restore-state".toPath()))
            assertTrue(fs.exists("$path.restore-rollback".toPath()))
            failRecovery = false
            manager.recoverInterruptedRestore()
            manager.recoverInterruptedRestore()
            assertEquals("previous database", fs.read(path.toPath()) { readUtf8() })
            assertEquals(0.3f, settings.volume)
            assertFalse(fs.exists("$path.restore-state".toPath()))
            assertFalse(fs.exists("$path.restore-rollback".toPath()))
        } finally {
            fs.deleteRecursively(directory)
        }
    }
}
