package com.metrolist.android.data

import android.database.Cursor
import androidx.sqlite.db.SupportSQLiteDatabase
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.daos.DatabaseDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

data class HistoryEntry(
    val id: Long,
    val songId: String,
    val title: String,
    val artists: String,
    val album: String?,
    val duration: Long?,
    val thumbnailUrl: String?,
    val playedAt: Long,
)

data class HistorySongStat(
    val songId: String,
    val title: String,
    val artists: String,
    val album: String?,
    val thumbnailUrl: String?,
    val playCount: Int,
    val lastPlayedAt: Long,
)

data class HistoryArtistStat(
    val name: String,
    val playCount: Int,
)

data class HistoryAlbumStat(
    val name: String,
    val artists: String,
    val thumbnailUrl: String?,
    val playCount: Int,
)

data class AccountOverview(
    val totalSongs: Int,
    val totalPlaylists: Int,
    val totalPlayTimeMs: Long,
)

class PlayHistoryRepository(
    private val database: MusicDatabase,
    private val dao: DatabaseDao,
) {
    private fun db(): SupportSQLiteDatabase = database.openHelper.writableDatabase

    suspend fun getRecentHistory(limit: Int = 500): List<HistoryEntry> = withContext(Dispatchers.IO) {
        query(
            """SELECT e.id, e.songId, s.title, s.albumName,
               COALESCE(s.thumbnailUrl, '') as thumbnail_url,
               COALESCE(s.duration, -1) as duration,
               e.timestamp as played_at_ms
               FROM event e LEFT JOIN song s ON e.songId = s.id
               ORDER BY e.timestamp DESC LIMIT ?""",
            arrayOf<Any?>(limit),
        ) { c -> buildList { while (c.moveToNext()) add(cursorToEntry(c)) } }
    }

    suspend fun getMostPlayed(
        limit: Int = 20,
        sinceMs: Long = 0L,
        untilMs: Long = Long.MAX_VALUE,
    ): List<HistorySongStat> = withContext(Dispatchers.IO) {
        query(
            """SELECT e.songId, s.title, s.albumName,
               COALESCE(s.thumbnailUrl, '') as thumbnail_url,
               COUNT(*) AS play_count, MAX(e.timestamp) AS last_played
               FROM event e LEFT JOIN song s ON e.songId = s.id
               WHERE e.timestamp >= ? AND e.timestamp <= ?
               GROUP BY e.songId ORDER BY play_count DESC, last_played DESC LIMIT ?""",
            arrayOf<Any?>(sinceMs, untilMs, limit),
        ) { c -> buildList { while (c.moveToNext()) add(cursorToSongStat(c)) } }
    }

    suspend fun getArtistStats(
        limit: Int = 20,
        sinceMs: Long = 0L,
        untilMs: Long = Long.MAX_VALUE,
    ): List<HistoryArtistStat> = withContext(Dispatchers.IO) {
        query(
            """SELECT a.name, COUNT(*) AS play_count
               FROM event e
               JOIN song_artist_map sam ON e.songId = sam.songId
               JOIN artist a ON sam.artistId = a.id
               WHERE e.timestamp >= ? AND e.timestamp <= ?
               GROUP BY a.id ORDER BY play_count DESC LIMIT ?""",
            arrayOf<Any?>(sinceMs, untilMs, limit),
        ) { c -> buildList { while (c.moveToNext()) add(HistoryArtistStat(c.getString(0), c.getInt(1))) } }
    }

    suspend fun getAlbumStats(
        limit: Int = 20,
        sinceMs: Long = 0L,
        untilMs: Long = Long.MAX_VALUE,
    ): List<HistoryAlbumStat> = withContext(Dispatchers.IO) {
        query(
            """SELECT s.albumName, GROUP_CONCAT(DISTINCT a.name) AS artists,
               COALESCE(s.thumbnailUrl, '') AS thumbnail_url, COUNT(*) AS play_count
               FROM event e
               JOIN song s ON e.songId = s.id
               LEFT JOIN song_artist_map sam ON s.id = sam.songId
               LEFT JOIN artist a ON sam.artistId = a.id
               WHERE e.timestamp >= ? AND e.timestamp <= ? AND s.albumName IS NOT NULL AND s.albumName != ''
               GROUP BY s.albumName ORDER BY play_count DESC LIMIT ?""",
            arrayOf<Any?>(sinceMs, untilMs, limit),
        ) { c -> buildList { while (c.moveToNext()) add(cursorToAlbumStat(c)) } }
    }

    suspend fun getAccountOverview(): AccountOverview = withContext(Dispatchers.IO) {
        AccountOverview(
            totalSongs = queryInt("SELECT COUNT(*) FROM song WHERE inLibrary IS NOT NULL"),
            totalPlaylists = queryInt("SELECT COUNT(*) FROM playlist WHERE bookmarkedAt IS NOT NULL OR isLocal = 1"),
            totalPlayTimeMs = queryLong("SELECT COALESCE(SUM(playTime), 0) FROM event"),
        )
    }

    suspend fun getArtistNamesForSong(songId: String): String = withContext(Dispatchers.IO) {
        query(
            "SELECT a.name FROM song_artist_map sam JOIN artist a ON sam.artistId = a.id WHERE sam.songId = ? ORDER BY sam.position",
            arrayOf<Any?>(songId),
        ) { names -> buildList { while (names.moveToNext()) add(names.getString(0)) }.joinToString(", ") }
    }

    suspend fun getRecentHistorySince(
        sinceMs: Long,
        untilMs: Long = Long.MAX_VALUE,
        limit: Int = 2000,
    ): List<HistoryEntry> = withContext(Dispatchers.IO) {
        query(
            """SELECT e.id, e.songId, s.title, s.albumName,
               COALESCE(s.thumbnailUrl, '') as thumbnail_url,
               COALESCE(s.duration, -1) as duration,
               e.timestamp as played_at_ms
               FROM event e LEFT JOIN song s ON e.songId = s.id
               WHERE e.timestamp >= ? AND e.timestamp <= ?
               ORDER BY e.timestamp DESC LIMIT ?""",
            arrayOf<Any?>(sinceMs, untilMs, limit),
        ) { c -> buildList { while (c.moveToNext()) add(cursorToEntry(c)) } }
    }

    suspend fun getScrobblesPerDay(sinceMs: Long, untilMs: Long = Long.MAX_VALUE): Map<String, Int> = withContext(Dispatchers.IO) {
        query(
            """SELECT (e.timestamp / 86400000) AS day, COUNT(*) AS count
               FROM event e WHERE e.timestamp >= ? AND e.timestamp <= ?
               GROUP BY day ORDER BY day ASC""",
            arrayOf<Any?>(sinceMs, untilMs),
        ) { c ->
            buildMap {
                while (c.moveToNext()) {
                    val dayNum = c.getLong(0)
                    val dateStr = Instant.fromEpochMilliseconds(dayNum * 86400000)
                        .toLocalDateTime(TimeZone.UTC).date.toString()
                    put(dateStr, c.getInt(1))
                }
            }
        }
    }

    suspend fun getScrobblesPerHour(sinceMs: Long, untilMs: Long = Long.MAX_VALUE): Map<Int, Int> = withContext(Dispatchers.IO) {
        query(
            """SELECT CAST((e.timestamp % 86400000) / 3600000 AS INTEGER) AS hour,
               COUNT(*) AS count
               FROM event e WHERE e.timestamp >= ? AND e.timestamp <= ?
               GROUP BY hour ORDER BY hour ASC""",
            arrayOf<Any?>(sinceMs, untilMs),
        ) { c -> buildMap { while (c.moveToNext()) put(c.getInt(0), c.getInt(1)) } }
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        dao.clearListenHistory()
    }

    suspend fun deleteHistoryEntry(id: Long) = withContext(Dispatchers.IO) {
        db().delete("event", "id = ?", arrayOf(id.toString()))
    }

    suspend fun updateHistoryEntry(id: Long, title: String, artists: String, album: String?) = withContext(Dispatchers.IO) {
        db().execSQL(
            "UPDATE song SET title = ?, albumName = ? WHERE id IN (SELECT songId FROM event WHERE id = ?)",
            arrayOf<Any?>(title, album, id),
        )
    }

    private fun <T> query(sql: String, args: Array<out Any?>, block: (Cursor) -> T): T {
        val cursor = db().query(sql, args)
        return cursor.use { block(it) }
    }

    private fun queryInt(sql: String): Int = query(sql, emptyArray<Any?>()) { c -> if (c.moveToFirst()) c.getInt(0) else 0 }

    private fun queryLong(sql: String): Long = query(sql, emptyArray<Any?>()) { c -> if (c.moveToFirst()) c.getLong(0) else 0L }

    private fun cursorToEntry(c: Cursor): HistoryEntry {
        val songId = c.getString(1)
        val artistNames = try {
            query(
                "SELECT a.name FROM song_artist_map sam JOIN artist a ON sam.artistId = a.id WHERE sam.songId = ? ORDER BY sam.position",
                arrayOf<Any?>(songId),
            ) { names -> buildList { while (names.moveToNext()) add(names.getString(0)) }.joinToString(", ") }
        } catch (_: Exception) { "" }

        return HistoryEntry(
            id = c.getLong(0),
            songId = songId,
            title = c.getString(2) ?: "",
            artists = artistNames,
            album = c.getString(3),
            duration = c.getLong(5).let { if (it >= 0) it else null },
            thumbnailUrl = c.getString(4),
            playedAt = c.getLong(6),
        )
    }

    private fun cursorToSongStat(c: Cursor): HistorySongStat = HistorySongStat(
        songId = c.getString(0),
        title = c.getString(1) ?: "",
        artists = "",
        album = c.getString(2),
        thumbnailUrl = c.getString(3),
        playCount = c.getInt(4),
        lastPlayedAt = c.getLong(5),
    )

    private fun cursorToAlbumStat(c: Cursor): HistoryAlbumStat = HistoryAlbumStat(
        name = c.getString(0) ?: "",
        artists = c.getString(1) ?: "",
        thumbnailUrl = c.getString(2),
        playCount = c.getInt(3),
    )
}
