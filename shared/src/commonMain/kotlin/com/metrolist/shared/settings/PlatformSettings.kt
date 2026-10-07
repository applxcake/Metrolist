/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.settings

import com.russhwolf.settings.Settings as KmpSettings

internal expect fun defaultKmpSettings(): KmpSettings

internal val largeSettingKeys = setOf("aiSlopBlocklistCache", "lastHomePageJson", "persistentPlaybackState", "playbackClientHealthJson")

internal interface FlushableSettings {
    fun flush()
}

internal fun migrateLargeSetting(
    settings: KmpSettings,
    key: String,
    fileExists: Boolean,
    write: (String) -> Unit,
) {
    val legacy = settings.getStringOrNull(key) ?: return
    // A committed file wins if the process died before removing the old preference.
    if (!fileExists) write(legacy)
    settings.remove(key)
}
