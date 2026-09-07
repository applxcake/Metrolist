package com.metrolist.shared.settings

import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import com.russhwolf.settings.Settings as KmpSettings

class BasePreferenceManagerTest {
    @Test
    fun unchangedValuesAreNotWrittenAgain() {
        val backing = CountingSettings()
        val preferences = TestPreferences(backing)

        preferences.enabled = true
        preferences.enabled = false
        preferences.enabled = false

        assertEquals(1, backing.booleanWrites)
    }

    @Test
    fun failedWritesDoNotUpdateTheCachedValue() {
        val backing = CountingSettings(failWrites = true)
        val preferences = TestPreferences(backing)

        assertFailsWith<IllegalStateException> { preferences.enabled = false }
        assertEquals(true, preferences.enabled)
    }

    private class TestPreferences(
        settings: KmpSettings,
    ) : BasePreferenceManager(settings) {
        var enabled by preference(true)
    }

    private class CountingSettings(
        private val delegate: KmpSettings = MapSettings(),
        private val failWrites: Boolean = false,
    ) : KmpSettings by delegate {
        var booleanWrites = 0

        override fun putBoolean(
            key: String,
            value: Boolean,
        ) {
            booleanWrites++
            check(!failWrites) { "write failed" }
            delegate.putBoolean(key, value)
        }
    }
}
