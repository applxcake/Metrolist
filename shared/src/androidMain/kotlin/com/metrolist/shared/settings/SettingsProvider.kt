package com.metrolist.shared.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.russhwolf.settings.Settings

/**
 * Lazily-initialized DataStore-backed Settings for Android.
 *
 * This must be initialized by calling [initializeAndroidSettings] from the Application class
 * with the app's DataStore instance. Using the same DataStore file ("settings") ensures
 * that preferences from the standalone Metrolist app are automatically preserved on upgrade.
 */
private var _androidSettings: Settings? = null

actual val settings: Settings
    get() {
        checkNotNull(_androidSettings) {
            "Settings not initialized. Call initializeAndroidSettings(dataStore) from your Application.onCreate()"
        }
        return _androidSettings!!
    }

/**
 * Initialize the Android Settings instance with the app's DataStore.
 *
 * Must be called once during Application startup, before any preferences are accessed.
 *
 * @param dataStore The DataStore instance — should use the same file name ("settings")
 *                  as the standalone Metrolist app to ensure seamless preference migration.
 */
fun initializeAndroidSettings(dataStore: DataStore<Preferences>) {
    _androidSettings = DataStoreSettingsWrapper(dataStore)
}
