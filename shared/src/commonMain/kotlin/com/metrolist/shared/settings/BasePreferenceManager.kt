/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.settings

import androidx.compose.runtime.mutableStateOf
import com.russhwolf.settings.Settings
import com.russhwolf.settings.get
import com.russhwolf.settings.set
import kotlin.enums.enumEntries
import kotlin.reflect.KProperty

/**
 * A reactive settings architecture designed specifically for the Metrolist project.
 * It provides property delegates that synchronize persistent [Settings] with Compose state,
 * allowing UI components to automatically recompose when a setting is updated.
 */
abstract class BasePreferenceManager(val settings: Settings) {

    /**
     * The core delegate that handles bidirectional synchronization between
     * disk storage ([Settings]) and memory ([androidx.compose.runtime.MutableState]).
     */
    protected class MetroSetting<T>(
        private val settings: Settings,
        private val key: String,
        private val defaultValue: T,
        private val getter: Settings.(String, T) -> T,
        private val setter: Settings.(String, T) -> Unit
    ) {
        // Persistent value is the source of truth for initial state
        private val state = mutableStateOf(settings.getter(key, defaultValue))

        operator fun getValue(thisRef: Any?, property: KProperty<*>): T = state.value

        operator fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
            // Optimization: avoid disk I/O and recomposition if the value hasn't changed
            if (state.value != value) {
                settings.setter(key, value)
                state.value = value
            }
        }
    }

    /**
     * Provider that resolves the preference key. If no key is explicitly provided,
     * it defaults to the name of the property.
     */
    protected class MetroSettingProvider<T>(
        private val settings: Settings,
        private val key: String?,
        private val defaultValue: T,
        private val getter: Settings.(String, T) -> T,
        private val setter: Settings.(String, T) -> Unit
    ) {
        operator fun provideDelegate(thisRef: Any?, property: KProperty<*>): MetroSetting<T> {
            return MetroSetting(settings, key ?: property.name, defaultValue, getter, setter)
        }
    }

    // --- Standard Preference Delegates ---

    protected fun preference(defaultValue: String, key: String? = null) =
        MetroSettingProvider(settings, key, defaultValue, Settings::get, Settings::set)

    protected fun preference(defaultValue: Boolean, key: String? = null) =
        MetroSettingProvider(settings, key, defaultValue, Settings::get, Settings::set)

    protected fun preference(defaultValue: Int, key: String? = null) =
        MetroSettingProvider(settings, key, defaultValue, Settings::get, Settings::set)

    protected fun preference(defaultValue: Float, key: String? = null) =
        MetroSettingProvider(settings, key, defaultValue, Settings::get, Settings::set)

    protected fun preference(defaultValue: Long, key: String? = null) =
        MetroSettingProvider(settings, key, defaultValue, Settings::get, Settings::set)

    /**
     * Enum preference delegate. Persists as a String (enum name) for stability.
     * Includes a fallback for legacy ordinal (Int) storage to ensure smooth migrations.
     */
    protected inline fun <reified E : Enum<E>> preference(defaultValue: E, key: String? = null) =
        MetroSettingProvider(
            settings = settings,
            key = key,
            defaultValue = defaultValue,
            getter = { k, d ->
                val name = getStringOrNull(k)
                if (name != null) {
                    runCatching { enumValueOf<E>(name) }.getOrDefault(d)
                } else {
                    // Legacy migration: try reading as Int ordinal
                    getIntOrNull(k)?.let { enumEntries<E>().getOrNull(it) } ?: d
                }
            },
            setter = { k, v -> putString(k, v.name) }
        )

    /**
     * Wipes all settings managed by this instance from persistent storage.
     */
    fun clear() = settings.clear()

    fun remove(key: String) = settings.remove(key)

    fun getString(key: String, defaultValue: String): String = settings.get(key, defaultValue)
    fun getStringOrNull(key: String): String? = settings.get(key)
    fun putString(key: String, value: String) { settings[key] = value }

    fun getInt(key: String, defaultValue: Int): Int = settings.get(key, defaultValue)
    fun putInt(key: String, value: Int) { settings[key] = value }

    fun getBoolean(key: String, defaultValue: Boolean): Boolean = settings.get(key, defaultValue)
    fun putBoolean(key: String, value: Boolean) { settings[key] = value }

    fun getFloat(key: String, defaultValue: Float): Float = settings.get(key, defaultValue)
    fun putFloat(key: String, value: Float) { settings[key] = value }

    fun getLong(key: String, defaultValue: Long): Long = settings.get(key, defaultValue)
    fun putLong(key: String, value: Long) { settings[key] = value }
}
