package com.metrolist.android.data

import android.database.Cursor
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import com.metrolist.shared.api.YouTubeHistoryEntry
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.daos.DatabaseDao
import com.metrolist.shared.db.entities.ArtistEntity
import com.metrolist.shared.db.entities.Event
import com.metrolist.shared.db.entities.SongArtistMap
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.isPodcast
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import timber.log.Timber
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.time.Instant

private const val HISTORY_LOG_TAG = "PlayHistory"
private const val LEGACY_UNKNOWN_ARTIST_ID = "unknown"

data class HistoryEntry(
    val id: Long,
    val songId: String,
    val title: String,
    val artists: String,
    val album: String?,
    val duration: Long?,
    val playTimeMs: Long,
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

internal fun mergeHistorySong(
    existing: SongEntity?,
    played: SongItem,
): SongEntity {
    val base = existing ?: SongEntity(id = played.id, title = played.title)
    return base.copy(
        title = base.title.ifBlank { played.title },
        duration = base.duration.takeIf { it > 0 } ?: played.duration?.toInt()?.takeIf { it > 0 } ?: -1,
        thumbnailUrl = base.thumbnailUrl?.takeIf { it.isNotBlank() } ?: played.thumbnail,
        albumId = base.albumId ?: played.album?.id,
        albumName = base.albumName?.takeIf { it.isNotBlank() } ?: played.album?.name,
        explicit = base.explicit || played.isExplicit,
        year = base.year ?: played.year,
        libraryAddToken = base.libraryAddToken ?: played.libraryAddToken,
        libraryRemoveToken = base.libraryRemoveToken ?: played.libraryRemoveToken,
        isLocal = base.isLocal || played.isLocal,
        isUploaded = base.isUploaded || played.isUploaded,
        isVideo = base.isVideo || played.isVideoSong,
        isEpisode = base.isEpisode || played.isPodcast,
        uploadEntityId = base.uploadEntityId ?: played.uploadEntityId,
    )
}

internal fun historyArtistId(
    songId: String,
    position: Int,
    artistId: String?,
): String = artistId?.takeIf { it.isNotBlank() } ?: "LH:$songId:$position"

internal fun resolveHistoryArtistId(
    songId: String,
    position: Int,
    incomingId: String?,
    incomingName: String,
    existingMaps: List<SongArtistMap>,
    existingArtists: Map<String, ArtistEntity>,
): String {
    incomingId?.takeIf { it.isNotBlank() }?.let { return it }
    val syntheticPrefix = "LH:$songId:"
    return existingMaps
        .filter { it.position == position && it.artistId != LEGACY_UNKNOWN_ARTIST_ID }
        .mapNotNull { existingArtists[it.artistId] }
        .filter { incomingName.isNotBlank() && it.name.trim().equals(incomingName.trim(), ignoreCase = true) }
        .minByOrNull { if (it.id.startsWith(syntheticPrefix)) 1 else 0 }
        ?.id ?: historyArtistId(songId, position, null)
}

internal fun obsoleteHistoryArtistMaps(
    songId: String,
    replacementIds: Set<String>,
    existingMaps: List<SongArtistMap>,
): List<SongArtistMap> {
    if (replacementIds.isEmpty()) return emptyList()
    val syntheticPrefix = "LH:$songId:"
    return existingMaps.filter { map ->
        map.artistId == LEGACY_UNKNOWN_ARTIST_ID ||
            (map.artistId.startsWith(syntheticPrefix) && map.artistId !in replacementIds)
    }
}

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

        val artistIds = BlockedContent.artistIds().toList()
        if (artistIds.isNotEmpty()) {
            val artistPlaceholders = placeholders(artistIds.size)
            clauses +=
                "NOT EXISTS (SELECT 1 FROM song_artist_map blocked_sam " +
                "WHERE blocked_sam.songId = $songColumn AND blocked_sam.artistId IN ($artistPlaceholders))"
            args.addAll(artistIds)
        }

        return SqlFilter(
            sql = clauses.takeIf { it.isNotEmpty() }?.joinToString(prefix = " AND ", separator = " AND ").orEmpty(),
            args = args,
        )
    }

    private fun placeholders(count: Int): String = List(count) { "?" }.joinToString(",")

    suspend fun getRecentHistory(limit: Int = 500): List<HistoryEntry> =
        withContext(Dispatchers.IO) {
            val filter = visibleHistoryFilter()
            query(
                """SELECT e.id, e.songId, s.title, s.albumName,
               COALESCE(s.thumbnailUrl, '') as thumbnail_url,
               COALESCE(s.duration, -1) as duration,
               e.playTime, e.timestamp as played_at_ms,
               e.source, e.remoteFeedbackToken
               FROM event e LEFT JOIN song s ON e.songId = s.id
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
            val filter = visibleHistoryFilter()
            query(
                """SELECT e.songId, s.title, s.albumName,
               COALESCE(s.thumbnailUrl, '') as thumbnail_url,
               COUNT(*) AS play_count, COALESCE(SUM(e.playTime), 0) AS total_play_time,
               MAX(e.timestamp) AS last_played
               FROM event e LEFT JOIN song s ON e.songId = s.id
               WHERE e.timestamp >= ? AND e.timestamp <= ? ${filter.sql}
               GROUP BY e.songId ORDER BY play_count DESC, last_played DESC LIMIT ?""",
                (listOf<Any?>(sinceMs, untilMs) + filter.args + limit).toTypedArray(),
            ) { c -> buildList { while (c.moveToNext()) add(cursorToSongStat(c)) } }
        }

    suspend fun getArtistStats(
        limit: Int = 20,
        sinceMs: Long = 0L,
        untilMs: Long = Long.MAX_VALUE,
    ): List<HistoryArtistStat> =
        withContext(Dispatchers.IO) {
            val filter = visibleHistoryFilter()
            query(
                """SELECT a.name, COUNT(*) AS play_count, COALESCE(SUM(e.playTime), 0) AS total_play_time,
               COALESCE(NULLIF(MAX(a.thumbnailUrl), ''), MAX(s.thumbnailUrl), '') AS thumbnail_url
               FROM event e
               JOIN song_artist_map sam ON e.songId = sam.songId
               JOIN artist a ON sam.artistId = a.id
               LEFT JOIN song s ON e.songId = s.id
               WHERE e.timestamp >= ? AND e.timestamp <= ? ${filter.sql}
               GROUP BY a.id ORDER BY play_count DESC LIMIT ?""",
                (listOf<Any?>(sinceMs, untilMs) + filter.args + limit).toTypedArray(),
            ) { c ->
                buildList {
                    while (c.moveToNext()) {
                        add(
                            HistoryArtistStat(c.getString(0), c.getInt(1), c.getLong(2), c.getString(3)),
                        )
                    }
                }
            }
        }

    suspend fun getAlbumStats(
        limit: Int = 20,
        sinceMs: Long = 0L,
        untilMs: Long = Long.MAX_VALUE,
    ): List<HistoryAlbumStat> =
        withContext(Dispatchers.IO) {
            val filter = visibleHistoryFilter()
            query(
                """SELECT s.albumName, GROUP_CONCAT(DISTINCT a.name) AS artists,
               COALESCE(s.thumbnailUrl, '') AS thumbnail_url, COUNT(*) AS play_count,
               COALESCE(SUM(e.playTime), 0) AS total_play_time
               FROM event e
               JOIN song s ON e.songId = s.id
               LEFT JOIN song_artist_map sam ON s.id = sam.songId
               LEFT JOIN artist a ON sam.artistId = a.id
               WHERE e.timestamp >= ? AND e.timestamp <= ? ${filter.sql} AND s.albumName IS NOT NULL AND s.albumName != ''
               GROUP BY s.albumName ORDER BY play_count DESC LIMIT ?""",
                (listOf<Any?>(sinceMs, untilMs) + filter.args + limit).toTypedArray(),
            ) { c -> buildList { while (c.moveToNext()) add(cursorToAlbumStat(c)) } }
        }

    suspend fun getAccountOverview(): AccountOverview =
        withContext(Dispatchers.IO) {
            val filter = visibleHistoryFilter()
            AccountOverview(
                totalSongs = queryInt("SELECT COUNT(*) FROM song WHERE inLibrary IS NOT NULL"),
                totalPlaylists = queryInt("SELECT COUNT(*) FROM playlist WHERE bookmarkedAt IS NOT NULL OR isLocal = 1"),
                totalPlayTimeMs =
                    queryLong("SELECT COALESCE(SUM(e.playTime), 0) FROM event e WHERE 1 = 1 ${filter.sql}", filter.args.toTypedArray())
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
               e.source, e.remoteFeedbackToken
               FROM event e LEFT JOIN song s ON e.songId = s.id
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
            upsertHistorySong(song)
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
                        "SELECT COALESCE(SUM(playTime), 0) FROM event WHERE songId = ?",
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
            val tokens =
                query(
                    "SELECT remoteFeedbackToken FROM event WHERE id IN (${placeholders(idList.size)})",
                    idList.toTypedArray(),
                ) { cursor ->
                    buildList {
                        while (cursor.moveToNext()) cursor.getString(0)?.takeIf(String::isNotBlank)?.let(::add)
                    }.distinct()
                }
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
        val songId =
            query("SELECT songId FROM event WHERE id = ?", arrayOf(id)) { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            } ?: return@withContext
        database.withTransaction {
            db().execSQL(
                "UPDATE song SET title = ?, albumName = ? WHERE id = ?",
                arrayOf<Any?>(title, album, songId),
            )
            dao.songArtistMap(songId).forEach { dao.delete(it) }
            artists.trim().takeIf(String::isNotEmpty)?.let { artistName ->
                val artistId = "LH:$songId"
                dao.upsert(ArtistEntity(id = artistId, name = artistName, isLocal = true))
                dao.upsert(SongArtistMap(songId = songId, artistId = artistId, position = 0))
            }
        }
    }

    suspend fun syncFromYouTubeHistory() =
        withContext(Dispatchers.IO) {
            val repository = GlobalYouTubeRepository.instance
            if (!repository.isHistorySyncEnabled()) return@withContext
            val now = System.currentTimeMillis()
            if (now - lastYouTubeHistorySyncAtMs < YOUTUBE_HISTORY_SYNC_INTERVAL_MS) return@withContext
            lastYouTubeHistorySyncAtMs = now

            repository.getHistory().forEachIndexed { index, entry ->
                importYouTubeHistoryEntry(entry, index)
            }
        }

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

        return HistoryEntry(
            id = c.getLong(0),
            songId = songId,
            title = c.getString(2) ?: "",
            artists = artistNames,
            album = c.getString(3),
            duration = c.getLong(5).let { if (it >= 0) it else null },
            thumbnailUrl = c.getString(4),
            playTimeMs = c.getLong(6),
            playedAt = c.getLong(7),
            source = c.getString(8) ?: "LOCAL",
            remoteFeedbackToken = c.getString(9),
        )
    }

    private suspend fun importYouTubeHistoryEntry(
        entry: YouTubeHistoryEntry,
        index: Int,
    ) {
        val song = entry.song
        if (song.id.isBlank()) return
        val playedAtMs = estimatePlayedAtMs(entry.playedText, index)
        if (entry.playedText.isNotBlank() &&
            updateImportedEntryIfPresent(entry.feedbackToken, playedAtMs, song.duration?.times(1000L) ?: 0L)
        ) {
            return
        }
        if (hasImportedEntry(song.id, entry.feedbackToken, playedAtMs)) return

        database.withTransaction {
            upsertHistorySong(song)
            dao.insert(
                Event(
                    songId = song.id,
                    timestamp = Instant.fromEpochMilliseconds(playedAtMs).toLocalDateTime(TimeZone.UTC),
                    playTime = song.duration?.times(1000L) ?: 0L,
                    source = "YOUTUBE",
                    remoteFeedbackToken = entry.feedbackToken,
                    remoteSynced = true,
                ),
            )
        }
        Timber.tag(HISTORY_LOG_TAG).d(
            "YouTube history imported songId=%s playedAtMs=%d artists=%d",
            song.id,
            playedAtMs,
            song.artists.size,
        )
    }

    private suspend fun upsertHistorySong(song: SongItem) {
        val existing = dao.getSongById(song.id)
        dao.upsert(mergeHistorySong(existing?.song, song))
        val existingMaps = existing?.artistMaps.orEmpty()
        val existingArtists = existing?.artists.orEmpty().associateBy { it.id }
        val resolvedArtistIds =
            song.artists.mapIndexed { index, artist ->
                resolveHistoryArtistId(
                    songId = song.id,
                    position = index,
                    incomingId = artist.id,
                    incomingName = artist.name,
                    existingMaps = existingMaps,
                    existingArtists = existingArtists,
                )
            }
        obsoleteHistoryArtistMaps(
            songId = song.id,
            replacementIds = resolvedArtistIds.toSet(),
            existingMaps = existingMaps,
        ).forEach { dao.delete(it) }
        song.artists.forEachIndexed { artistIndex, artist ->
            val artistId = resolvedArtistIds[artistIndex]
            val stored = dao.getArtistById(artistId)
            dao.upsert(
                stored?.copy(
                    name = artist.name.ifBlank { stored.name },
                    thumbnailUrl = artist.thumbnail ?: stored.thumbnailUrl,
                ) ?: ArtistEntity(
                    id = artistId,
                    name = artist.name,
                    thumbnailUrl = artist.thumbnail,
                    isLocal = artist.id.isNullOrBlank(),
                ),
            )
            dao.upsert(SongArtistMap(songId = song.id, artistId = artistId, position = artistIndex))
        }
    }

    private fun hasImportedEntry(
        songId: String,
        feedbackToken: String?,
        playedAtMs: Long,
    ): Boolean {
        if (!feedbackToken.isNullOrBlank()) {
            val byToken = queryInt("SELECT COUNT(*) FROM event WHERE remoteFeedbackToken = ?", arrayOf(feedbackToken))
            if (byToken > 0) return true
        }
        val dayStart = playedAtMs - (playedAtMs % DAY_MS)
        return queryInt(
            "SELECT COUNT(*) FROM event WHERE source = 'YOUTUBE' AND songId = ? AND timestamp >= ? AND timestamp < ?",
            arrayOf<Any?>(songId, dayStart, dayStart + DAY_MS),
        ) > 0
    }

    private fun updateImportedEntryIfPresent(
        feedbackToken: String?,
        playedAtMs: Long,
        playTimeMs: Long,
    ): Boolean {
        if (feedbackToken.isNullOrBlank()) return false
        val existingId = queryLong("SELECT id FROM event WHERE remoteFeedbackToken = ?", arrayOf(feedbackToken)) ?: return false
        db().execSQL(
            "UPDATE event SET timestamp = ?, playTime = ?, source = 'YOUTUBE', remoteSynced = true WHERE id = ?",
            arrayOf<Any?>(playedAtMs, playTimeMs, existingId),
        )
        return true
    }

    private fun remoteFeedbackTokenForEvent(id: Long): String? =
        query("SELECT remoteFeedbackToken FROM event WHERE id = ?", arrayOf<Any?>(id)) { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }

    private fun estimatePlayedAtMs(
        playedText: String,
        index: Int,
    ): Long {
        val now = System.currentTimeMillis()
        val lower = playedText.lowercase()
        val count = Regex("""\d+""").find(lower)?.value?.toLongOrNull() ?: 1L
        parseHistoryMonth(lower)?.let { monthStartMs ->
            return monthStartMs + 12 * 3_600_000L + index * 5 * 60_000L
        }
        val base =
            when {
                "today" in lower -> now - (index + 1L) * 5 * 60_000L
                "minute" in lower -> now - count * 60_000L
                "hour" in lower -> now - count * 3_600_000L
                "day" in lower && "today" !in lower -> now - count * DAY_MS
                "week" in lower && "this week" !in lower && "last week" !in lower -> now - count * 7 * DAY_MS
                "month" in lower && "this month" !in lower && "last month" !in lower -> now - count * 30 * DAY_MS
                "year" in lower -> now - count * 365 * DAY_MS
                "yesterday" in lower -> now - DAY_MS
                "last week" in lower -> now - 10 * DAY_MS
                "this week" in lower -> now - 3 * DAY_MS
                "last month" in lower -> now - 45 * DAY_MS
                "this month" in lower -> now - 15 * DAY_MS
                else -> now
            }
        return base - index * 1000L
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

    private fun cursorToSongStat(c: Cursor): HistorySongStat =
        HistorySongStat(
            songId = c.getString(0),
            title = c.getString(1) ?: "",
            artists = "",
            album = c.getString(2),
            thumbnailUrl = c.getString(3),
            playCount = c.getInt(4),
            totalPlayTimeMs = c.getLong(5),
            lastPlayedAt = c.getLong(6),
        )

    private fun cursorToAlbumStat(c: Cursor): HistoryAlbumStat =
        HistoryAlbumStat(
            name = c.getString(0) ?: "",
            artists = c.getString(1) ?: "",
            thumbnailUrl = c.getString(2),
            playCount = c.getInt(3),
            totalPlayTimeMs = c.getLong(4),
        )

    private companion object {
        const val DAY_MS = 86_400_000L
        const val YOUTUBE_HISTORY_SYNC_INTERVAL_MS = 5 * 60 * 1000L
        val HISTORY_MONTH_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
        var lastYouTubeHistorySyncAtMs = 0L
    }
}
