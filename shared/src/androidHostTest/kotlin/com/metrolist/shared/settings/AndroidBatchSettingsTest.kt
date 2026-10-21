package com.metrolist.shared.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [33])
class AndroidBatchSettingsTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun synchronousReadsUseOneSnapshotAndSuccessfulWritesPublishTheirCommittedValues() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val store = PreferenceDataStoreFactory.create(scope = scope) { temporary.root.resolve("settings.preferences_pb") }
        var reads = 0
        val counted =
            object : DataStore<Preferences> by store {
                override val data: Flow<Preferences> =
                    flow {
                        reads++
                        emit(store.data.first())
                    }
            }
        try {
            val settings = AndroidBatchSettings(counted)
            repeat(300) { assertEquals("default", settings.getString("missing", "default")) }
            assertEquals(1, reads)
            settings.putString("name", "saved")
            settings.putBoolean("enabled", true)
            settings.putInt("count", 42)
            settings.putLong("position", 1234L)
            settings.putFloat("volume", 0.5f)
            settings.putDouble("precise", 0.25)
            assertEquals("saved", settings.getStringOrNull("name"))
            assertEquals(true, settings.getBooleanOrNull("enabled"))
            assertEquals(42, settings.getIntOrNull("count"))
            assertEquals(1234L, settings.getLongOrNull("position"))
            assertEquals(0.5f, settings.getFloatOrNull("volume"))
            assertEquals(0.25, settings.getDoubleOrNull("precise"))
            assertEquals(6, settings.size)
            settings.remove("count")
            assertEquals(false, settings.hasKey("count"))
            assertEquals(1, reads)
            val reopened = AndroidBatchSettings(store)
            assertEquals("saved", reopened.getStringOrNull("name"))
            assertEquals(null, reopened.getIntOrNull("count"))
            settings.clear()
            assertEquals(emptySet(), settings.keys)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun wrappedImportAndRollbackEachCommitPreferencesOnce() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val store = PreferenceDataStoreFactory.create(scope = scope) { temporary.root.resolve("settings.preferences_pb") }
        var writes = 0
        val counted =
            object : DataStore<Preferences> by store {
                override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
                    writes++
                    return store.updateData(transform)
                }
            }
        try {
            val context = RuntimeEnvironment.getApplication()
            val backing = AndroidFileSettings(context, AndroidSecureSettings(context, AndroidBatchSettings(counted)))
            backing.flush()
            val settings = Settings(backing)
            val snapshot = settings.exportBackupSettings()
            writes = 0
            settings.importBackupSettings(
                PortableSettings(
                    entries =
                        listOf(
                            PortableSetting("lastHomePageJson", SettingType.STRING, "home"),
                            PortableSetting("playerCanvasEnabled", SettingType.BOOLEAN, "true"),
                            PortableSetting("enableAnimatedCovers", SettingType.BOOLEAN, "true"),
                        ),
                ),
            )
            assertEquals(1, writes)
            assertEquals("home", settings.lastHomePageJson)
            assertEquals(true, settings.enableAnimatedCovers)
            settings.restoreBackupSettingsSnapshot(snapshot)
            assertEquals(2, writes)
            assertEquals("", settings.lastHomePageJson)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun failedBatchDoesNotCommitPartialPreferences() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val store = PreferenceDataStoreFactory.create(scope = scope) { temporary.root.resolve("settings.preferences_pb") }
        try {
            val settings = AndroidBatchSettings(store)
            settings.putString("value", "old")
            assertFailsWith<NumberFormatException> {
                settings.applyBatch(
                    listOf(
                        PortableSetting("value", SettingType.STRING, "new"),
                        PortableSetting("bad", SettingType.INT, "invalid"),
                    ),
                    setOf("value"),
                )
            }
            assertEquals("old", settings.getStringOrNull("value"))
        } finally {
            scope.cancel()
        }
    }
}
