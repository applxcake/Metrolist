@file:OptIn(ExperimentalSettingsApi::class, ExperimentalSettingsImplementation::class)

package com.metrolist.shared.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.russhwolf.settings.ExperimentalSettingsApi
import com.russhwolf.settings.ExperimentalSettingsImplementation
import com.russhwolf.settings.Settings
import com.russhwolf.settings.coroutines.toBlockingSettings
import com.russhwolf.settings.datastore.DataStoreSettings
import kotlinx.coroutines.runBlocking

internal class AndroidBatchSettings(
    private val store: DataStore<Preferences>,
) : Settings by DataStoreSettings(store).toBlockingSettings(),
    BatchSettings {
    override fun applyBatch(
        entries: List<PortableSetting>,
        removedKeys: Set<String>,
    ) {
        runBlocking {
            store.edit { preferences ->
                preferences
                    .asMap()
                    .keys
                    .filter { it.name in removedKeys }
                    .forEach { preferences.remove(it) }
                entries.forEach { entry ->
                    when (entry.type) {
                        SettingType.STRING -> preferences[stringPreferencesKey(entry.key)] = entry.value
                        SettingType.BOOLEAN -> preferences[booleanPreferencesKey(entry.key)] = entry.value.toBooleanStrict()
                        SettingType.INT -> preferences[intPreferencesKey(entry.key)] = entry.value.toInt()
                        SettingType.LONG -> preferences[longPreferencesKey(entry.key)] = entry.value.toLong()
                        SettingType.FLOAT -> preferences[floatPreferencesKey(entry.key)] = entry.value.toFloat()
                    }
                }
            }
        }
    }
}
