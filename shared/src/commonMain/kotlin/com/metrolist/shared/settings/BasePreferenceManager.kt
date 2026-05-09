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

abstract class BasePreferenceManager(val settings: Settings) {

    protected class PreferenceDelegate<T>(
        private val settings: Settings,
        private val key: String,
        private val defaultValue: T,
        private val getter: Settings.(String, T) -> T,
        private val setter: Settings.(String, T) -> Unit
    ) {
        private val state = mutableStateOf(settings.getter(key, defaultValue))

        operator fun getValue(thisRef: Any?, property: KProperty<*>): T = state.value

        operator fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
            if (state.value != value) {
                settings.setter(key, value)
                state.value = value
            }
        }
    }

    protected class PreferenceProvider<T>(
        private val settings: Settings,
        private val key: String?,
        private val defaultValue: T,
        private val getter: Settings.(String, T) -> T,
        private val setter: Settings.(String, T) -> Unit
    ) {
        operator fun provideDelegate(thisRef: Any?, property: KProperty<*>): PreferenceDelegate<T> {
            return PreferenceDelegate(settings, key ?: property.name, defaultValue, getter, setter)
        }
    }

    protected fun preference(defaultValue: String, key: String? = null) =
        PreferenceProvider(settings, key, defaultValue, Settings::get, Settings::set)

    protected fun preference(defaultValue: Boolean, key: String? = null) =
        PreferenceProvider(settings, key, defaultValue, Settings::get, Settings::set)

    protected fun preference(defaultValue: Int, key: String? = null) =
        PreferenceProvider(settings, key, defaultValue, Settings::get, Settings::set)

    protected fun preference(defaultValue: Float, key: String? = null) =
        PreferenceProvider(settings, key, defaultValue, Settings::get, Settings::set)

    protected fun preference(defaultValue: Long, key: String? = null) =
        PreferenceProvider(settings, key, defaultValue, Settings::get, Settings::set)

    protected inline fun <reified E : Enum<E>> preference(defaultValue: E, key: String? = null) =
        PreferenceProvider(
            settings = settings,
            key = key,
            defaultValue = defaultValue,
            getter = { k, d ->
                val name = getStringOrNull(k)
                if (name != null) {
                    runCatching { enumValueOf<E>(name) }.getOrDefault(d)
                } else {
                    getIntOrNull(k)?.let { enumEntries<E>().getOrNull(it) } ?: d
                }
            },
            setter = { k, v -> putString(k, v.name) }
        )
}
