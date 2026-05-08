package com.metrolist.shared.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * A [Settings] implementation that wraps an AndroidX [DataStore].
 *
 * This preserves full compatibility with existing preferences stored by the standalone
 * Metrolist app, since the same DataStore file ("settings") is used.
 *
 * Note: All operations are synchronous (using [runBlocking]) to satisfy the [Settings] interface.
 * For reactive/coroutine-based access, use the DataStore directly or the Flow-based APIs
 * available in the androidApp module.
 */
class DataStoreSettingsWrapper(
    private val dataStore: DataStore<Preferences>,
) : Settings {
    private suspend fun preferences(): Preferences = dataStore.data.first()

    override fun getBoolean(
        key: String,
        defaultValue: Boolean,
    ): Boolean = runBlocking { preferences()[booleanPreferencesKey(key)] ?: defaultValue }

    override fun getBooleanOrNull(key: String): Boolean? = runBlocking { preferences()[booleanPreferencesKey(key)] }

    override fun getDouble(
        key: String,
        defaultValue: Double,
    ): Double = getStringOrNull(key)?.toDoubleOrNull() ?: defaultValue

    override fun getDoubleOrNull(key: String): Double? = getStringOrNull(key)?.toDoubleOrNull()

    override fun getFloat(
        key: String,
        defaultValue: Float,
    ): Float = runBlocking { preferences()[floatPreferencesKey(key)] ?: defaultValue }

    override fun getFloatOrNull(key: String): Float? = runBlocking { preferences()[floatPreferencesKey(key)] }

    override fun getInt(
        key: String,
        defaultValue: Int,
    ): Int = runBlocking { preferences()[intPreferencesKey(key)] ?: defaultValue }

    override fun getIntOrNull(key: String): Int? = runBlocking { preferences()[intPreferencesKey(key)] }

    override fun getLong(
        key: String,
        defaultValue: Long,
    ): Long = runBlocking { preferences()[longPreferencesKey(key)] ?: defaultValue }

    override fun getLongOrNull(key: String): Long? = runBlocking { preferences()[longPreferencesKey(key)] }

    override fun getString(
        key: String,
        defaultValue: String,
    ): String = runBlocking { preferences()[stringPreferencesKey(key)] ?: defaultValue }

    override fun getStringOrNull(key: String): String? = runBlocking { preferences()[stringPreferencesKey(key)] }

    override fun hasKey(key: String): Boolean = runBlocking {
        val prefs = preferences()
        prefs.contains(booleanPreferencesKey(key)) ||
            prefs.contains(floatPreferencesKey(key)) ||
            prefs.contains(intPreferencesKey(key)) ||
            prefs.contains(longPreferencesKey(key)) ||
            prefs.contains(stringPreferencesKey(key))
    }

    override fun putBoolean(
        key: String,
        value: Boolean,
    ) {
        runBlocking {
            dataStore.edit { it[booleanPreferencesKey(key)] = value }
        }
    }

    override fun putDouble(
        key: String,
        value: Double,
    ) {
        putString(key, value.toString())
    }

    override fun putFloat(
        key: String,
        value: Float,
    ) {
        runBlocking {
            dataStore.edit { it[floatPreferencesKey(key)] = value }
        }
    }

    override fun putInt(
        key: String,
        value: Int,
    ) {
        runBlocking {
            dataStore.edit { it[intPreferencesKey(key)] = value }
        }
    }

    override fun putLong(
        key: String,
        value: Long,
    ) {
        runBlocking {
            dataStore.edit { it[longPreferencesKey(key)] = value }
        }
    }

    override fun putString(
        key: String,
        value: String,
    ) {
        runBlocking {
            dataStore.edit { it[stringPreferencesKey(key)] = value }
        }
    }

    override fun remove(key: String) {
        runBlocking {
            dataStore.edit {
                it.remove(booleanPreferencesKey(key))
                it.remove(floatPreferencesKey(key))
                it.remove(intPreferencesKey(key))
                it.remove(longPreferencesKey(key))
                it.remove(stringPreferencesKey(key))
            }
        }
    }

    override fun clear() {
        runBlocking {
            dataStore.edit { it.clear() }
        }
    }

    override val keys: Set<String>
        get() = runBlocking { preferences().asMap().keys.map { it.name }.toSet() }

    override val size: Int
        get() = runBlocking { preferences().asMap().size }
}
