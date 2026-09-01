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
const val LEGACY_SPEED_DIAL_MAX_ROWS = 1_000
const val LIKED_SONGS_SETTING_KEY = "likedSongsJson"

object BackupArchiveLimits {
    const val DATABASE_BYTES = 512L * 1024L * 1024L
    const val SETTINGS_BYTES = 10L * 1024L * 1024L
    const val MANIFEST_BYTES = 64L * 1024L
    const val UNKNOWN_ENTRY_BYTES = 10L * 1024L * 1024L
    const val ENTRY_COUNT = 16
    const val TOTAL_UNCOMPRESSED_BYTES = 600L * 1024L * 1024L
}

fun BackupManifest.requireSupportedFormat() {
    require(formatVersion in 1..BackupManifest.CURRENT_FORMAT_VERSION) { "Unsupported backup format" }
}

fun shouldMigrateDatabaseLikes(settingKeys: Set<String>?): Boolean = LIKED_SONGS_SETTING_KEY !in settingKeys.orEmpty()

fun shouldConvertRestoredDatabase(
    backupVersion: Int,
    backupIdentityHash: String?,
    currentVersion: Int,
    currentIdentityHash: String?,
): Boolean {
    require(backupVersion <= currentVersion) {
        "Backup database version $backupVersion is newer than supported version $currentVersion"
    }
    return backupVersion < currentVersion ||
        backupIdentityHash == null ||
        currentIdentityHash == null ||
        backupIdentityHash != currentIdentityHash
}

fun legacySpeedDialIndexExpression(sourceTable: String): String =
    """
    (SELECT COUNT(*) - 1
    FROM legacy.${sourceTable.sqlIdentifier()} AS earlier_speed_dial
    WHERE earlier_speed_dial.createDate < legacy_speed_dial.createDate
        OR (earlier_speed_dial.createDate = legacy_speed_dial.createDate
            AND earlier_speed_dial.id <= legacy_speed_dial.id))
    """.trimIndent()

fun legacyTableSourceExpression(
    sourceTable: String,
    needsSpeedDialIndex: Boolean,
): String =
    buildString {
        append("legacy.")
        append(sourceTable.sqlIdentifier())
        if (needsSpeedDialIndex) append(" AS legacy_speed_dial")
    }

private fun String.sqlIdentifier(): String = "\"${replace("\"", "\"\"")}\""
