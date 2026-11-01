package com.metrolist.shared.settings

import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import com.russhwolf.settings.Settings as KmpSettings

@OptIn(ExperimentalCoroutinesApi::class)
class LazySettingsTest {
    @Test
    fun constructionReadsOnlyMigrationAndCompatibilityDefaultsThenFirstAccessReadsOneKey() {
        val backing = MapSettings("settingsMigrationVersion" to 13, "keepScreenOnMode" to 0)
        val store = CountingSettings(backing)
        val settings = Settings(store)
        assertEquals(
            setOf("settingsMigrationVersion", "sliderTrackThicknessDp", "enableAppleMusicArtistArtwork", "libraryContentSort"),
            store.reads.keys,
        )
        store.reads.clear()

        assertTrue(settings.dynamicTheme)
        assertTrue(settings.dynamicTheme)
        assertEquals(mapOf("dynamicTheme" to 1), store.reads)
        assertFalse(backing.hasKey("dynamicTheme"))
        settings.dynamicTheme = false
        assertFalse(settings.dynamicTheme)
        assertEquals(mapOf("dynamicTheme" to 1), store.reads)
        assertEquals(false, backing.getBooleanOrNull("dynamicTheme"))
    }

    @Test
    fun untouchedKeysRoundTripWithoutInitializingDelegates() {
        val original =
            Settings(
                MapSettings(
                    "dynamicTheme" to false,
                    "savedWidth" to 1440,
                    "selectedThemeColor" to 42L,
                    "volume" to 0.75f,
                    "blockedSongIds" to "one,two",
                    "themeMode" to ThemeMode.DARK.ordinal,
                ),
            ).exportBackupSettings()
        val store = CountingSettings(MapSettings())
        val settings = Settings(store)
        store.reads.clear()
        settings.importBackupSettings(original)
        assertEquals(
            setOf("enableAppleMusicArtistArtwork", "libraryContentSort"),
            store.reads.keys,
            "Restore must refresh only the compatibility defaults read during construction",
        )
        assertEquals(original, settings.exportBackupSettings())
        store.reads.clear()
        assertFalse(settings.dynamicTheme)
        assertEquals(1440, settings.savedWidth)
        assertEquals(42L, settings.selectedThemeColor)
        assertEquals(0.75f, settings.volume)
        assertEquals("one,two", settings.blockedSongIds)
        assertEquals(ThemeMode.DARK, settings.themeMode)
        assertTrue(store.reads.values.all { it == 1 })
    }

    @Test
    fun snapshotFlowObservesFirstReadWritesRestoreAndRemoval() =
        runTest {
            val store = CountingSettings(MapSettings())
            val settings = Settings(store)
            val values = mutableListOf<Boolean>()
            val observer = backgroundScope.launch { snapshotFlow { settings.dynamicTheme }.collect(values::add) }
            runCurrent()
            assertEquals(listOf(true), values)
            settings.dynamicTheme = false
            Snapshot.sendApplyNotifications()
            runCurrent()
            assertEquals(listOf(true, false), values)
            settings.savedWidth = 900
            Snapshot.sendApplyNotifications()
            runCurrent()
            assertEquals(listOf(true, false), values)
            settings.importBackupSettings(PortableSettings(entries = listOf(PortableSetting("dynamicTheme", SettingType.BOOLEAN, "true"))))
            Snapshot.sendApplyNotifications()
            runCurrent()
            assertEquals(listOf(true, false, true), values)
            settings.dynamicTheme = false
            Snapshot.sendApplyNotifications()
            runCurrent()
            settings.restoreBackupSettingsSnapshot(PortableSettings(entries = emptyList()))
            Snapshot.sendApplyNotifications()
            runCurrent()
            assertEquals(listOf(true, false, true, false, true), values)
            observer.cancel()
        }

    @Test
    fun batchRefreshLeavesUnreadKeysLazyAndUpdatesReadKeys() {
        val store = CountingSettings(MapSettings())
        val settings = Settings(store)
        assertEquals("", settings.blockedSongIds)
        store.reads.clear()
        settings.applyStringBatch(mapOf("blockedSongIds" to "song", "blockedArtistIds" to "artist"))
        assertEquals(mapOf("blockedSongIds" to 1), store.reads)
        assertEquals("song", settings.blockedSongIds)
        assertEquals("artist", settings.blockedArtistIds)
    }

    private class CountingSettings(
        private val backing: KmpSettings,
    ) : KmpSettings by backing {
        val reads = mutableMapOf<String, Int>()

        private fun <T> read(
            key: String,
            block: () -> T,
        ): T {
            reads[key] = reads.getOrElse(key) { 0 } + 1
            return block()
        }

        override fun getString(
            key: String,
            defaultValue: String,
        ) = read(key) { backing.getString(key, defaultValue) }

        override fun getStringOrNull(key: String) = read(key) { backing.getStringOrNull(key) }

        override fun getBoolean(
            key: String,
            defaultValue: Boolean,
        ) = read(key) { backing.getBoolean(key, defaultValue) }

        override fun getBooleanOrNull(key: String) = read(key) { backing.getBooleanOrNull(key) }

        override fun getInt(
            key: String,
            defaultValue: Int,
        ) = read(key) { backing.getInt(key, defaultValue) }

        override fun getIntOrNull(key: String) = read(key) { backing.getIntOrNull(key) }

        override fun getLong(
            key: String,
            defaultValue: Long,
        ) = read(key) { backing.getLong(key, defaultValue) }

        override fun getLongOrNull(key: String) = read(key) { backing.getLongOrNull(key) }

        override fun getFloat(
            key: String,
            defaultValue: Float,
        ) = read(key) { backing.getFloat(key, defaultValue) }

        override fun getFloatOrNull(key: String) = read(key) { backing.getFloatOrNull(key) }
    }
}
