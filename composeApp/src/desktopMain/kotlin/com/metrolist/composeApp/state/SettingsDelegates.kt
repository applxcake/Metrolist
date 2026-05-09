/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.state
import com.metrolist.shared.settings.settings

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

class BooleanSetting(private val key: String, private val default: Boolean = false) :
    ReadWriteProperty<Any?, Boolean> {

    private val state: MutableState<Boolean> =
        mutableStateOf(settings.getBoolean(key, default))

    override fun getValue(thisRef: Any?, property: KProperty<*>): Boolean = state.value

    override fun setValue(thisRef: Any?, property: KProperty<*>, value: Boolean) {
        if (state.value != value) {
            state.value = value
            settings.putBoolean(key, value)
        }
    }
}

class StringSetting(private val key: String, private val default: String = "") :
    ReadWriteProperty<Any?, String> {

    private val state: MutableState<String> = mutableStateOf(settings.getString(key, default))

    override fun getValue(thisRef: Any?, property: KProperty<*>): String = state.value

    override fun setValue(thisRef: Any?, property: KProperty<*>, value: String) {
        if (state.value != value) {
            state.value = value
            settings.putString(key, value)
        }
    }
}

class FloatSetting(private val key: String, private val default: Float = 0f) :
    ReadWriteProperty<Any?, Float> {

    private val state: MutableState<Float> = mutableStateOf(settings.getFloat(key, default))

    override fun getValue(thisRef: Any?, property: KProperty<*>): Float = state.value

    override fun setValue(thisRef: Any?, property: KProperty<*>, value: Float) {
        if (state.value != value) {
            state.value = value
            settings.putFloat(key, value)
        }
    }
}

class IntSetting(private val key: String, private val default: Int = 0) :
    ReadWriteProperty<Any?, Int> {

    private val state: MutableState<Int> = mutableStateOf(settings.getInt(key, default))

    override fun getValue(thisRef: Any?, property: KProperty<*>): Int = state.value

    override fun setValue(thisRef: Any?, property: KProperty<*>, value: Int) {
        if (state.value != value) {
            state.value = value
            settings.putInt(key, value)
        }
    }
}

class LongSetting(private val key: String, private val default: Long = 0L) :
    ReadWriteProperty<Any?, Long> {

    private val state: MutableState<Long> = mutableStateOf(settings.getLong(key, default))

    override fun getValue(thisRef: Any?, property: KProperty<*>): Long = state.value

    override fun setValue(thisRef: Any?, property: KProperty<*>, value: Long) {
        if (state.value != value) {
            state.value = value
            settings.putLong(key, value)
        }
    }
}
