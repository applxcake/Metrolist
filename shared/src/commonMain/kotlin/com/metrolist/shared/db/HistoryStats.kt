package com.metrolist.shared.db

import androidx.room.RoomRawQuery
import com.metrolist.shared.db.entities.HistoryStatExclusion
import com.metrolist.shared.settings.BlockedContent
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

// Group immutable credits before decoding their JSON; never split artist names on commas.
data class HistoryStatGroup(
    val songId: String,
    val title: String,
    val artists: String,
    val artistNamesJson: String?,
    val album: String?,
    val albumId: String?,
    val thumbnailUrl: String?,
    val hasSnapshot: Boolean,
    val playCount: Int,
    val playTimeMs: Long,
    val lastPlayedAt: Long,
)

data class HistoryArtistCredit(
    val songId: String,
    val name: String,
    val thumbnailUrl: String?,
)

data class HistoryBucket(
    val bucket: String,
    val playCount: Int,
)

data class HistoryArtistStatistic(
    val name: String,
    val playCount: Int,
    val playTimeMs: Long,
    val thumbnailUrl: String?,
)

data class HistoryAlbumStatistic(
    val name: String,
    val artists: String,
    val thumbnailUrl: String?,
    val playCount: Int,
    val playTimeMs: Long,
)

private fun historyStatsQuery(
    select: String,
    sinceMs: Long,
    untilMs: Long,
    catalogArtistIds: Boolean,
    suffix: String = "",
): RoomRawQuery {
    val args = mutableListOf<Any>(sinceMs, untilMs)
    val filters = mutableListOf("e.timestamp BETWEEN ? AND ?")
    filters += "NOT EXISTS (SELECT 1 FROM history_stat_exclusion b WHERE b.kind = 'song' AND b.value = e.songId)"
    filters += """NOT EXISTS (SELECT 1 FROM history_stat_exclusion b WHERE b.kind = 'name' AND
        ((h.artistNamesJson IS NOT NULL AND instr(lower(h.artistNamesJson), lower(b.encodedValue)) > 0)
        OR (h.eventId IS NOT NULL AND h.artistNamesJson IS NULL AND lower(trim(h.artists)) = lower(b.value))))"""
    if (catalogArtistIds) {
        filters += """NOT (h.eventId IS NULL AND EXISTS (
            SELECT 1 FROM song_artist_map m JOIN history_stat_exclusion b ON b.kind = 'artist' AND b.value = m.artistId
            WHERE m.songId = e.songId))"""
    } else {
        filters += """NOT (h.eventId IS NULL AND EXISTS (
            SELECT 1 FROM history_stat_exclusion b WHERE b.kind = 'name' AND lower(b.value) =
            lower(trim(COALESCE((SELECT GROUP_CONCAT(name, ', ') FROM
                (SELECT a.name FROM song_artist_map m JOIN artist a ON a.id = m.artistId WHERE m.songId = e.songId ORDER BY m.position)), '')))))"""
    }
    val where = filters.joinToString(" AND ")
    val sql =
        "$select FROM event e JOIN song s ON s.id = e.songId " +
            "LEFT JOIN history_snapshot h ON h.eventId = e.id WHERE $where $suffix"
    return RoomRawQuery(sql) { statement ->
        args.forEachIndexed { index, value ->
            when (value) {
                is Long -> statement.bindLong(index + 1, value)
                is String -> statement.bindText(index + 1, value)
            }
        }
    }
}

// Population and consumption share a transaction so concurrent statistics requests cannot mix snapshots.
private suspend fun <T> MusicDatabase.withHistoryStatExclusions(block: suspend () -> T): T =
    withDatabaseTransaction {
        val artists = BlockedContent.artists()
        val entries =
            BlockedContent.songIds().map { HistoryStatExclusion("song", it) } +
                artists.map { HistoryStatExclusion("artist", it.id) } +
                artists.mapNotNull { artist ->
                    artist.name.trim().takeIf(String::isNotBlank)?.let { name ->
                        HistoryStatExclusion("name", name, Json.encodeToString(name))
                    }
                }
        dao().clearHistoryStatExclusions()
        entries.chunked(250).forEach { dao().insertHistoryStatExclusions(it) }
        block()
    }

suspend fun MusicDatabase.historyStatisticsTotals(
    sinceMs: Long,
    untilMs: Long,
    catalogArtistIds: Boolean = false,
): HistoryTotals =
    withHistoryStatExclusions {
        dao().historyStatsTotals(
            historyStatsQuery(
                "SELECT COUNT(*) AS playCount, COALESCE(SUM(CASE WHEN e.playTimeKnown THEN e.playTime ELSE 0 END), 0) AS playTimeMs",
                sinceMs,
                untilMs,
                catalogArtistIds,
            ),
        )
    }

private suspend fun MusicDatabase.statGroups(
    sinceMs: Long,
    untilMs: Long,
    catalogArtistIds: Boolean,
    songsOnly: Boolean = false,
): List<HistoryStatGroup> =
    withHistoryStatExclusions {
        dao().historyStatGroups(
            historyStatsQuery(
                """SELECT e.songId, COALESCE(h.title, s.title) AS title,
                COALESCE(h.artists, (SELECT GROUP_CONCAT(name, ', ') FROM (SELECT a.name FROM song_artist_map m JOIN artist a ON a.id = m.artistId WHERE m.songId = e.songId ORDER BY m.position)), '') AS artists,
                h.artistNamesJson, h.eventId IS NOT NULL AS hasSnapshot,
                CASE WHEN h.eventId IS NOT NULL THEN h.album ELSE s.albumName END AS album,
                CASE WHEN h.eventId IS NOT NULL THEN h.albumId ELSE s.albumId END AS albumId,
                CASE WHEN h.eventId IS NOT NULL THEN h.thumbnailUrl ELSE s.thumbnailUrl END AS thumbnailUrl,
                COUNT(*) AS playCount, SUM(CASE WHEN e.playTimeKnown THEN e.playTime ELSE 0 END) AS playTimeMs, MAX(e.timestamp) AS lastPlayedAt""",
                sinceMs,
                untilMs,
                catalogArtistIds,
                if (songsOnly) {
                    "GROUP BY e.songId ORDER BY playCount DESC, lastPlayedAt DESC"
                } else {
                    "GROUP BY e.songId, h.title, h.artists, h.artistNamesJson, h.album, h.albumId, h.thumbnailUrl, (h.eventId IS NOT NULL) ORDER BY lastPlayedAt DESC"
                },
            ),
        )
    }

suspend fun MusicDatabase.historySongStatistics(
    sinceMs: Long,
    untilMs: Long,
    catalogArtistIds: Boolean = false,
): List<HistoryStatGroup> = statGroups(sinceMs, untilMs, catalogArtistIds, songsOnly = true)

private suspend fun MusicDatabase.statCredits(
    groups: List<HistoryStatGroup>,
    catalogArtistIds: Boolean,
): Map<String, List<String>> =
    if (catalogArtistIds) {
        groups
            .filterNot { it.hasSnapshot }
            .map { it.songId }
            .distinct()
            .chunked(500)
            .flatMap { dao().historyArtistCredits(it) }
            .groupBy({ it.songId }, { it.name })
    } else {
        emptyMap()
    }

private fun HistoryStatGroup.names(credits: Map<String, List<String>>): List<String> =
    (artistNamesJson?.let { Json.decodeFromString<List<String>>(it) } ?: credits[songId]?.takeUnless { hasSnapshot } ?: listOf(artists))
        .map(String::trim)
        .filter(String::isNotBlank)
        .distinct()

suspend fun MusicDatabase.historyArtistStatistics(
    sinceMs: Long,
    untilMs: Long,
    catalogArtistIds: Boolean = false,
): List<HistoryArtistStatistic> {
    val groups = statGroups(sinceMs, untilMs, catalogArtistIds)
    val artistMetadata =
        if (catalogArtistIds) {
            groups
                .map { it.songId }
                .distinct()
                .chunked(500)
                .flatMap { dao().historyArtistCredits(it) }
        } else {
            emptyList()
        }
    val credits = artistMetadata.groupBy({ it.songId }, { it.name })
    val portraits = artistMetadata.associate { (it.songId to it.name) to it.thumbnailUrl }
    return groups
        .flatMap { group -> group.names(credits).map { it to group } }
        .groupBy({ it.first }, { it.second })
        .map { (name, plays) ->
            HistoryArtistStatistic(
                name,
                plays.sumOf { it.playCount },
                plays.sumOf { it.playTimeMs },
                plays.firstNotNullOfOrNull { portraits[it.songId to name] } ?: plays.first().thumbnailUrl,
            )
        }.sortedByDescending { it.playCount }
}

suspend fun MusicDatabase.historyAlbumStatistics(
    sinceMs: Long,
    untilMs: Long,
    catalogArtistIds: Boolean = false,
): List<HistoryAlbumStatistic> {
    val groups = statGroups(sinceMs, untilMs, catalogArtistIds)
    val credits = statCredits(groups, catalogArtistIds)
    return groups
        .filter { !it.album.isNullOrBlank() }
        .groupBy { it.albumId to it.album.takeIf { _ -> it.albumId == null } }
        .values
        .flatMap { albumGroups ->
            if (albumGroups.first().albumId != null) return@flatMap listOf(albumGroups)
            val leads = albumGroups.map { it.names(credits).firstOrNull() ?: it.artists }.toSet()
            val aliases =
                leads.associateWith { lead ->
                    var end = lead.indexOf(", ")
                    while (end >= 0 && lead.substring(0, end) !in leads) end = lead.indexOf(", ", end + 2)
                    if (end >= 0) lead.substring(0, end) else lead
                }
            albumGroups.groupBy { aliases.getValue(it.names(credits).firstOrNull() ?: it.artists) }.values
        }.map { plays ->
            val latest = plays.first()
            HistoryAlbumStatistic(
                requireNotNull(latest.album),
                if (catalogArtistIds) latest.names(credits).joinToString(", ") else latest.artists,
                latest.thumbnailUrl,
                plays.sumOf { it.playCount },
                plays.sumOf { it.playTimeMs },
            )
        }.sortedByDescending { it.playCount }
}

suspend fun MusicDatabase.historyTimeBuckets(
    sinceMs: Long,
    untilMs: Long,
    hourly: Boolean,
    localTime: Boolean,
    catalogArtistIds: Boolean = false,
): List<HistoryBucket> {
    val format = if (hourly) "%H" else "%Y-%m-%d"
    val zone = if (localTime) ", 'localtime'" else ""
    return withHistoryStatExclusions {
        dao().historyStatBuckets(
            historyStatsQuery(
                "SELECT strftime('$format', e.timestamp / 1000, 'unixepoch'$zone) AS bucket, COUNT(*) AS playCount",
                sinceMs,
                untilMs,
                catalogArtistIds,
                "GROUP BY bucket ORDER BY bucket",
            ),
        )
    }
}
