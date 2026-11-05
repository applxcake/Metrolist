package com.metrolist.shared.db.entities

import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

/** Immutable per-play metadata, separate from the editable song catalog. */
@Entity(
    tableName = "history_snapshot",
    foreignKeys = [ForeignKey(entity = Event::class, parentColumns = ["id"], childColumns = ["eventId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("eventId", unique = true), Index("remoteFeedbackToken")],
)
data class HistorySnapshot(
    @PrimaryKey val eventId: Long,
    val title: String,
    val artists: String,
    val album: String?,
    val duration: Long?,
    val thumbnailUrl: String?,
    // Retain the legacy token even when an existing Room event already owns the unique event token.
    val remoteFeedbackToken: String? = null,
    val artistNamesJson: String? = null,
    val albumId: String? = null,
)

/** Tombstones intentionally outlive deleted events and survive backups. */
@Entity(
    tableName = "history_provenance",
    primaryKeys = ["source", "legacyId"],
    foreignKeys = [ForeignKey(entity = Event::class, parentColumns = ["id"], childColumns = ["eventId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("eventId"), Index("legacyId", "songId")],
)
data class HistoryProvenance(
    val source: String,
    val legacyId: Long,
    val songId: String,
    val playedAt: Long,
    val remoteFeedbackToken: String?,
    val eventId: Long?,
)

/** Older restored Room backups have no tombstones: never replay surviving recovery files into them. */
@Entity(tableName = "history_import_policy")
data class HistoryImportPolicy(
    @PrimaryKey val id: Int = 1,
    val enabled: Boolean = true,
)
