package com.metrolist.android.data

import android.database.Cursor
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import com.metrolist.shared.db.HISTORY_SNAPSHOT_ARTIST_MATCH_SQL
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.StoredHistoryRow
import com.metrolist.shared.db.daos.DatabaseDao
import com.metrolist.shared.db.entities.Event
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.db.estimateHistoryPlayedAtMs
import com.metrolist.shared.db.history
import com.metrolist.shared.db.historyAlbumPlays
import com.metrolist.shared.db.historyArtistArtwork
import com.metrolist.shared.db.historyArtistPlays
import com.metrolist.shared.db.syncYouTubeHistory
import com.metrolist.shared.db.updateHistoryEntry
import com.metrolist.shared.db.upsertHistorySong
import com.metrolist.shared.db.visibleHistory
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.time.Instant

private const val HISTORY_LOG_TAG = "PlayHistory"

data class HistoryEntry(
    val id: Long,
    val songId: String,
    val title: String,
    val artists: String,
    val album: String?,
    val duration: Long?,
    val playTimeMs: Long?,
    val thumbnailUrl: String?,
    val playedAt: Long,
    val source: String,
    val remoteFeedbackToken: String?,
)

data class HistorySongStat(
    val songId: String,
    val title: String,
    val artists: String,
    val album: String?,
    val thumbnailUrl: String?,
    val playCount: Int,
    val totalPlayTimeMs: Long,
    val lastPlayedAt: Long,
)

data class HistoryArtistStat(
    val name: String,
    val playCount: Int,
    val totalPlayTimeMs: Long,
    val thumbnailUrl: String?,
)

data class HistoryAlbumStat(
    val name: String,
    val artists: String,
    val thumbnailUrl: String?,
    val playCount: Int,
    val totalPlayTimeMs: Long,
)

data class AccountOverview(
    val totalSongs: Int,
    val totalPlaylists: Int,
    val totalPlayTimeMs: Long,
)

data class SongListeningStats(
    val totalListening: Int,
    val totalTimeMs: Long,
)

class PlayHistoryRepository(
    private val database: MusicDatabase,
    private val dao: DatabaseDao,
) {
    private fun db(): SupportSQLiteDatabase = database.openHelper.writableDatabase

    private data class SqlFilter(
        val sql: String,
        val args: List<Any?> = emptyList(),
    )

    private fun visibleHistoryFilter(songColumn: String = "e.songId"): SqlFilter {
        val clauses = mutableListOf<String>()
        val args = mutableListOf<Any?>()

        val songIds = BlockedContent.songIds().toList()
        if (songIds.isNotEmpty()) {
            clauses += "$songColumn NOT IN (${placeholders(songIds.size)})"
            args.addAll(songIds)
        }

        BlockedContent.artists().map { it.name.trim() }.filter(String::isNotBlank).forEach { name ->
            clauses +=
                "NOT EXISTS (SELECT 1 FROM history_snapshot blocked_snapshot WHERE blocked_snapshot.eventId = e.id AND $HISTORY_SNAPSHOT_ARTIST_MATCH_SQL)"
            args += Json.encodeToString(name)
            args += name
        }

        val artistIds = BlockedContent.artistIds().toList()
        if (artistIds.isNotEmpty()) {
            val artistPlaceholders = placeholders(artistIds.size)
            clauses +=
                "NOT EXISTS (SELECT 1 FROM song_artist_map blocked_sam " +
                "WHERE blocked_sam.songId = $songColumn AND blocked_sam.artistId IN ($artistPlaceholders) " +
                "AND NOT EXISTS (SELECT 1 FROM history_snapshot WHERE eventId = e.id))"
            args.addAll(artistIds)
        }

        return SqlFilter(
            sql = clauses.takeIf { it.isNotEmpty() }?.joinToString(prefix = " AND ", separator = " AND ").orEmpty(),
            args = args,
        )
    }

    private fun placeholders(count: Int): String = List(count) { "?" }.joinToString(",")

    // ponytail: full scan for snapshot-aware stats; use indexed aggregation if history grows beyond device memory.
    private suspend fun visibleRows(
        sinceMs: Long,
        untilMs: Long,
    ): List<StoredHistoryRow> {
        val rows = database.history().visibleHistory().filter { it.playedAt in sinceMs..untilMs }
        val blocked = BlockedContent.artistIds()
        if (blocked.isEmpty()) return rows
        val blockedSongs =
            rows
                .filter { it.artistNames == null }
                .map { it.songId }
                .distinct()
                .filter { id -> dao.songArtistMap(id).any { it.artistId in blocked } }
                .toSet()
        return rows.filterNot { it.artistNames == null && it.songId in blockedSongs }
    }

    private suspend fun visibleStatRows(
        sinceMs: Long,
        untilMs: Long,
    ): List<StoredHistoryRow> {
        val rows = visibleRows(sinceMs, untilMs)
        val catalogArtists =
            rows.filter { it.artistNames == null }.map { it.songId }.distinct().associateWith { songId ->
                dao
                    .getSongById(songId)
                    ?.orderedArtists
                    ?.map { it.name }
                    .orEmpty()
            }
        return rows.map { row -> if (row.artistNames == null) row.copy(artistNames = catalogArtists[row.songId].orEmpty()) else row }
    }

    suspend fun getRecentHistory(limit: Int = 500): List<HistoryEntry> =
        withContext(Dispatchers.IO) {
            val filter = visibleHistoryFilter()
            query(
                """SELECT e.id, e.songId, s.title, s.albumName,
               COALESCE(s.thumbnailUrl, '') as thumbnail_url,
               COALESCE(s.duration, -1) as duration,
               e.playTime, e.timestamp as played_at_ms,
               e.source, e.remoteFeedbackToken, e.playTimeKnown,
               h.eventId, h.title, h.artists, h.album, h.duration, h.thumbnailUrl, h.remoteFeedbackToken
               FROM event e LEFT JOIN song s ON e.songId = s.id LEFT JOIN history_snapshot h ON h.eventId = e.id
               WHERE 1 = 1 ${filter.sql}
               ORDER BY e.timestamp DESC LIMIT ?""",
                (filter.args + limit).toTypedArray(),
            ) { c -> buildList { while (c.moveToNext()) add(cursorToEntry(c)) } }
        }

    suspend fun getMostPlayed(
        limit: Int = 20,
        sinceMs: Long = 0L,
        untilMs: Long = Long.MAX_VALUE,
    ): List<HistorySongStat> =
        withContext(Dispatchers.IO) {
            visibleRows(sinceMs, untilMs)
                .groupBy { it.songId }
                .values
                .map { plays ->
                    val latest = plays.maxBy { it.playedAt }
                    HistorySongStat(
                        latest.songId,
                        latest.title,
                        latest.artists,
                        latest.album,
                        latest.thumbnailUrl,
                        plays.size,
                        plays.sumOf {
                            it.playTimeMs
                                ?: 0L
                        },
                        latest.playedAt,
                    )
                }.sortedWith(compareByDescending<HistorySongStat> { it.playCount }.thenByDescending { it.lastPlayedAt })
                .take(limit)
        }

    suspend fun getArtistStats(
        limit: Int = 20,
        sinceMs: Long = 0L,
        untilMs: Long = Long.MAX_VALUE,
    ): List<HistoryArtistStat> =
        withContext(Dispatchers.IO) {
            visibleStatRows(sinceMs, untilMs)
                .historyArtistPlays()
                .entries
                .sortedByDescending { it.value.size }
                .take(limit)
                .map { (name, plays) ->
                    HistoryArtistStat(name, plays.size, plays.sumOf { it.playTimeMs ?: 0L }, dao.historyArtistArtwork(name, plays))
                }
        }

    suspend fun getAlbumStats(
        limit: Int = 20,
        sinceMs: Long = 0L,
        untilMs: Long = Long.MAX_VALUE,
    ): List<HistoryAlbumStat> =
        withContext(Dispatchers.IO) {
            visibleStatRows(sinceMs, untilMs)
                .historyAlbumPlays()
                .map { plays ->
                    val latest = plays.first()
                    HistoryAlbumStat(
                        requireNotNull(latest.album),
                        latest.artistNames.orEmpty().joinToString(", "),
                        latest.thumbnailUrl,
                        plays.size,
                        plays.sumOf { it.playTimeMs ?: 0L },
                    )
                }.sortedByDescending { it.playCount }
                .take(limit)
        }

    suspend fun getAccountOverview(): AccountOverview =
        withContext(Dispatchers.IO) {
            val filter = visibleHistoryFilter()
            AccountOverview(
                totalSongs = queryInt("SELECT COUNT(*) FROM song WHERE inLibrary IS NOT NULL"),
                totalPlaylists = queryInt("SELECT COUNT(*) FROM playlist WHERE bookmarkedAt IS NOT NULL OR isLocal = 1"),
                totalPlayTimeMs =
                    queryLong(
                        "SELECT COALESCE(SUM(CASE WHEN e.playTimeKnown = 1 THEN e.playTime ELSE 0 END), 0) FROM event e WHERE 1 = 1 ${filter.sql}",
                        filter.args.toTypedArray(),
                    )
                        ?: 0L,
            )
        }

    suspend fun getArtistNamesForSong(songId: String): String =
        withContext(Dispatchers.IO) {
            query(
                "SELECT a.name FROM song_artist_map sam JOIN artist a ON sam.artistId = a.id WHERE sam.songId = ? ORDER BY sam.position",
                arrayOf<Any?>(songId),
            ) { names -> buildList { while (names.moveToNext()) add(names.getString(0)) }.joinToString(", ") }
        }

    suspend fun getRecentHistorySince(
        sinceMs: Long,
        untilMs: Long = Long.MAX_VALUE,
        limit: Int = 2000,
    ): List<HistoryEntry> =
        withContext(Dispatchers.IO) {
            val filter = visibleHistoryFilter()
            query(
                """SELECT e.id, e.songId, s.title, s.albumName,
               COALESCE(s.thumbnailUrl, '') as thumbnail_url,
               COALESCE(s.duration, -1) as duration,
               e.playTime, e.timestamp as played_at_ms,
               e.source, e.remoteFeedbackToken, e.playTimeKnown,
               h.eventId, h.title, h.artists, h.album, h.duration, h.thumbnailUrl, h.remoteFeedbackToken
               FROM event e LEFT JOIN song s ON e.songId = s.id LEFT JOIN history_snapshot h ON h.eventId = e.id
               WHERE e.timestamp >= ? AND e.timestamp <= ? ${filter.sql}
               ORDER BY e.timestamp DESC LIMIT ?""",
                (listOf<Any?>(sinceMs, untilMs) + filter.args + limit).toTypedArray(),
            ) { c -> buildList { while (c.moveToNext()) add(cursorToEntry(c)) } }
        }

    suspend fun getScrobblesPerDay(
        sinceMs: Long,
        untilMs: Long = Long.MAX_VALUE,
    ): Map<String, Int> =
        withContext(Dispatchers.IO) {
            val filter = visibleHistoryFilter()
            query(
                """SELECT (e.timestamp / 86400000) AS day, COUNT(*) AS count
               FROM event e WHERE e.timestamp >= ? AND e.timestamp <= ? ${filter.sql}
               GROUP BY day ORDER BY day ASC""",
                (listOf<Any?>(sinceMs, untilMs) + filter.args).toTypedArray(),
            ) { c ->
                buildMap {
                    while (c.moveToNext()) {
                        val dayNum = c.getLong(0)
                        val dateStr =
                            Instant
                                .fromEpochMilliseconds(dayNum * 86400000)
                                .toLocalDateTime(TimeZone.UTC)
                                .date
                                .toString()
                        put(dateStr, c.getInt(1))
                    }
                }
            }
        }

    suspend fun getScrobblesPerHour(
        sinceMs: Long,
        untilMs: Long = Long.MAX_VALUE,
    ): Map<Int, Int> =
        withContext(Dispatchers.IO) {
            val filter = visibleHistoryFilter()
            query(
                """SELECT CAST((e.timestamp % 86400000) / 3600000 AS INTEGER) AS hour,
               COUNT(*) AS count
               FROM event e WHERE e.timestamp >= ? AND e.timestamp <= ? ${filter.sql}
               GROUP BY hour ORDER BY hour ASC""",
                (listOf<Any?>(sinceMs, untilMs) + filter.args).toTypedArray(),
            ) { c -> buildMap { while (c.moveToNext()) put(c.getInt(0), c.getInt(1)) } }
        }

    suspend fun recordLocalPlay(
        song: SongItem,
        playTimeMs: Long,
    ) = withContext(Dispatchers.IO) {
        if (song.id.isBlank()) return@withContext
        database.withTransaction {
            dao.upsertHistorySong(song)
            dao.incrementTotalPlayTime(song.id, playTimeMs)
            dao.insert(
                Event(
                    songId = song.id,
                    timestamp = Instant.fromEpochMilliseconds(System.currentTimeMillis()).toLocalDateTime(TimeZone.UTC),
                    playTime = playTimeMs,
                    source = "LOCAL",
                ),
            )
        }
        Timber.tag(HISTORY_LOG_TAG).d(
            "local play recorded songId=%s playTimeMs=%d artists=%d",
            song.id,
            playTimeMs,
            song.artists.size,
        )
    }

    suspend fun getSongListeningStats(songId: String): SongListeningStats =
        withContext(Dispatchers.IO) {
            SongListeningStats(
                totalListening = queryInt("SELECT COUNT(*) FROM event WHERE songId = ?", arrayOf<Any?>(songId)),
                totalTimeMs =
                    queryLong(
                        "SELECT COALESCE(SUM(CASE WHEN playTimeKnown = 1 THEN playTime ELSE 0 END), 0) FROM event WHERE songId = ?",
                        arrayOf<Any?>(songId),
                    ) ?: 0L,
            )
        }

    suspend fun deleteHistoryEntry(
        id: Long,
        deleteRemote: Boolean = false,
    ) = deleteHistoryEntries(setOf(id), deleteRemote)

    suspend fun deleteHistoryEntries(
        ids: Set<Long>,
        deleteRemote: Boolean = false,
    ) = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext
        val idList = ids.toList()
        if (deleteRemote) {
            val tokens = dao.historyTokens(idList).mapNotNull { it?.takeIf(String::isNotBlank) }.distinct()
            GlobalYouTubeRepository.instance.removeHistoryItems(tokens)
        }
        db().delete("event", "id IN (${placeholders(idList.size)})", idList.map(Long::toString).toTypedArray())
    }

    suspend fun updateHistoryEntry(
        id: Long,
        title: String,
        artists: String,
        album: String?,
    ) = withContext(Dispatchers.IO) {
        database.updateHistoryEntry(id, title, artists, album)
    }

    suspend fun syncFromYouTubeHistory() = withContext(Dispatchers.IO) { database.syncYouTubeHistory(::estimatePlayedAtMs) }

    private fun <T> query(
        sql: String,
        args: Array<out Any?>,
        block: (Cursor) -> T,
    ): T {
        val cursor = db().query(sql, args)
        return cursor.use { block(it) }
    }

    private fun queryInt(sql: String): Int = query(sql, emptyArray<Any?>()) { c -> if (c.moveToFirst()) c.getInt(0) else 0 }

    private fun queryLong(sql: String): Long = query(sql, emptyArray<Any?>()) { c -> if (c.moveToFirst()) c.getLong(0) else 0L }

    private fun cursorToEntry(c: Cursor): HistoryEntry {
        val songId = c.getString(1)
        val artistNames =
            try {
                query(
                    "SELECT a.name FROM song_artist_map sam JOIN artist a ON sam.artistId = a.id WHERE sam.songId = ? ORDER BY sam.position",
                    arrayOf<Any?>(songId),
                ) { names -> buildList { while (names.moveToNext()) add(names.getString(0)) }.joinToString(", ") }
            } catch (_: Exception) {
                ""
            }

        val hasSnapshot = !c.isNull(11)
        return HistoryEntry(
            id = c.getLong(0),
            songId = songId,
            title = if (hasSnapshot) c.getString(12) else c.getString(2) ?: "",
            artists = if (hasSnapshot) c.getString(13) else artistNames,
            album = c.getString(if (hasSnapshot) 14 else 3),
            duration = if (hasSnapshot) c.getLong(15).takeUnless { c.isNull(15) } else c.getLong(5).takeIf { it >= 0 },
            thumbnailUrl = c.getString(if (hasSnapshot) 16 else 4),
            playTimeMs = c.getLong(6).takeIf { c.getInt(10) != 0 },
            playedAt = c.getLong(7),
            source = c.getString(8) ?: "LOCAL",
            remoteFeedbackToken = if (hasSnapshot) c.getString(17) ?: c.getString(9) else c.getString(9),
        )
    }

    private fun estimatePlayedAtMs(
        playedText: String,
        index: Int,
    ): Long? {
        val now = System.currentTimeMillis()
        val lower = playedText.trim().lowercase()
        parseHistoryMonth(lower)?.let { monthStartMs ->
            return monthStartMs + 12 * 3_600_000L + index * 5 * 60_000L
        }
        if (lower == "today") return now - (index + 1L) * 5 * 60_000L
        return estimateHistoryPlayedAtMs(playedText, index, now)
    }

    private fun parseHistoryMonth(text: String): Long? =
        runCatching {
            YearMonth
                .parse(text.replaceFirstChar { it.titlecase(Locale.ENGLISH) }, HISTORY_MONTH_FORMAT)
                .atDay(15)
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        }.getOrNull()

    private fun queryInt(
        sql: String,
        args: Array<out Any?>,
    ): Int = query(sql, args) { c -> if (c.moveToFirst()) c.getInt(0) else 0 }

    private fun queryLong(
        sql: String,
        args: Array<out Any?>,
    ): Long? = query(sql, args) { c -> if (c.moveToFirst()) c.getLong(0) else null }

    private companion object {
        val HISTORY_MONTH_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
    }
}
