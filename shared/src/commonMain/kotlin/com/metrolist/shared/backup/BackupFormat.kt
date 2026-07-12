package com.metrolist.shared.backup

import kotlinx.serialization.Serializable

@Serializable
data class BackupManifest(
    val formatVersion: Int = CURRENT_FORMAT_VERSION,
    val platform: BackupPlatform,
    val databaseVersion: Int? = null,
) {
    companion object {
        const val CURRENT_FORMAT_VERSION = 2
    }
}

@Serializable
enum class BackupPlatform { ANDROID, DESKTOP }

const val BACKUP_MANIFEST_ENTRY = "backup.json"
const val BACKUP_DATABASE_ENTRY = "song.db"
const val BACKUP_SETTINGS_ENTRY = "settings.json"
const val LEGACY_SETTINGS_ENTRY = "settings.preferences_pb"
