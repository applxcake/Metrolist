package com.metrolist.shared.settings

import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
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

    private class TestPreferences(
        settings: KmpSettings,
    ) : BasePreferenceManager(settings) {
        var enabled by preference(true)
    }

    private class CountingSettings(
        private val delegate: KmpSettings = MapSettings(),
    ) : KmpSettings by delegate {
        var booleanWrites = 0

        override fun putBoolean(
            key: String,
            value: Boolean,
        ) {
            booleanWrites++
            delegate.putBoolean(key, value)
        }
    }
}
