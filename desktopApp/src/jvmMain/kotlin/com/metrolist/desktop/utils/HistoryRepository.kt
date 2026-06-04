/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.utils

import com.metrolist.shared.model.SongItem
import java.io.File
import java.sql.Connection
import java.sql.DriverManager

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

data class HistoryStat(
    val songId: String,
    val title: String,
    val artists: String,
    val album: String?,
    val thumbnailUrl: String?,
    val playCount: Int,
    val lastPlayedAt: Long,
)

data class ArtistStat(
    val name: String,
    val playCount: Int,
)

data class AlbumStat(
    val name: String,
    val artists: String,
    val thumbnailUrl: String?,
    val playCount: Int,
)

object HistoryRepository {
    private val dbFile: File by lazy {
        val oldDir = File(System.getProperty("user.home"), ".metrolist")
        val oldFile = File(oldDir, "history.db")

        val newDir = File(XdgUtils.getXdgDataHome(), "metrolist")
        val newFile = File(newDir, "history.db")

        if (oldFile.exists() && !newFile.exists()) {
            newDir.mkdirs()
            oldFile.renameTo(newFile)
        }

        if (!newFile.exists()) {
            newDir.mkdirs()
        }
        newFile
    }

    private val connection: Connection by lazy {
        Class.forName("org.sqlite.JDBC")
        DriverManager.getConnection("jdbc:sqlite:${dbFile.absolutePath}").also { conn ->
            conn.createStatement().use { stmt ->
                stmt.execute(
                    """
                    CREATE TABLE IF NOT EXISTS play_history (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        song_id TEXT NOT NULL,
                        title TEXT NOT NULL,
                        artists TEXT NOT NULL,
                        album TEXT,
                        duration INTEGER,
                        thumbnail_url TEXT,
                        played_at INTEGER NOT NULL
                    );
                    CREATE TABLE IF NOT EXISTS scrobble_queue (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        track TEXT NOT NULL,
                        artist TEXT NOT NULL,
                        album TEXT,
                        album_artist TEXT,
                        duration INTEGER,
                        timestamp INTEGER NOT NULL
                    );
                    """.trimIndent(),
                )
                // Migration: add album/duration columns if they don't exist
                try {
                    stmt.execute("ALTER TABLE play_history ADD COLUMN album TEXT")
                } catch (_: Exception) {
                }
                try {
                    stmt.execute("ALTER TABLE play_history ADD COLUMN duration INTEGER")
                } catch (_: Exception) {
                }
                stmt.execute("CREATE INDEX IF NOT EXISTS idx_played_at ON play_history(played_at)")
                stmt.execute("CREATE INDEX IF NOT EXISTS idx_song_id   ON play_history(song_id)")
            }
        }
    }

    fun recordPlay(song: SongItem) {
        try {
            connection
                .prepareStatement(
                    "INSERT INTO play_history(song_id, title, artists, album, duration, thumbnail_url, played_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                ).use { stmt ->
                    stmt.setString(1, song.id)
                    stmt.setString(2, song.title)
                    stmt.setString(3, song.artists.joinToString(", ") { it.name })
                    stmt.setString(4, song.album?.name)
                    stmt.setObject(5, song.duration)
                    stmt.setString(6, song.thumbnail)
                    stmt.setLong(7, System.currentTimeMillis())
                    stmt.executeUpdate()
                }

            connection.createStatement().use { stmt ->
                stmt.execute(
                    "DELETE FROM play_history WHERE id NOT IN (SELECT id FROM play_history ORDER BY played_at DESC LIMIT 5000)",
                )
            }
        } catch (_: Exception) {
        }
    }

    fun getRecentHistory(limit: Int = 50): List<HistoryEntry> =
        try {
            connection
                .prepareStatement(
                    "SELECT id, song_id, title, artists, album, duration, thumbnail_url, played_at FROM play_history ORDER BY played_at DESC LIMIT ?",
                ).use { stmt ->
                    stmt.setInt(1, limit)
                    val rs = stmt.executeQuery()
                    buildList {
                        while (rs.next()) {
                            add(
                                HistoryEntry(
                                    id = rs.getLong("id"),
                                    songId = rs.getString("song_id"),
                                    title = rs.getString("title"),
                                    artists = rs.getString("artists"),
                                    album = rs.getString("album"),
                                    duration = rs.getObject("duration") as? Long,
                                    thumbnailUrl = rs.getString("thumbnail_url"),
                                    playedAt = rs.getLong("played_at"),
                                ),
                            )
                        }
                    }
                }
        } catch (_: Exception) {
            emptyList()
        }

    fun getMostPlayed(
        limit: Int = 20,
        sinceMs: Long = 0L,
        untilMs: Long = Long.MAX_VALUE,
    ): List<HistoryStat> =
        try {
            connection
                .prepareStatement(
                    """
                    SELECT song_id, title, artists, album, thumbnail_url,
                           COUNT(*) AS play_count, MAX(played_at) AS last_played
                    FROM play_history
                    WHERE played_at >= ? AND played_at <= ?
                    GROUP BY song_id
                    ORDER BY play_count DESC, last_played DESC
                    LIMIT ?
                    """.trimIndent(),
                ).use { stmt ->
                    stmt.setLong(1, sinceMs)
                    stmt.setLong(2, untilMs)
                    stmt.setInt(3, limit)
                    val rs = stmt.executeQuery()
                    buildList {
                        while (rs.next()) {
                            add(
                                HistoryStat(
                                    songId = rs.getString("song_id"),
                                    title = rs.getString("title"),
                                    artists = rs.getString("artists"),
                                    album = rs.getString("album"),
                                    thumbnailUrl = rs.getString("thumbnail_url"),
                                    playCount = rs.getInt("play_count"),
                                    lastPlayedAt = rs.getLong("last_played"),
                                ),
                            )
                        }
                    }
                }
        } catch (_: Exception) {
            emptyList()
        }

    fun getArtistStats(
        limit: Int = 20,
        sinceMs: Long = 0L,
        untilMs: Long = Long.MAX_VALUE,
    ): List<ArtistStat> =
        try {
            val rows =
                connection
                    .prepareStatement(
                        "SELECT artists FROM play_history WHERE played_at >= ? AND played_at <= ? ORDER BY played_at DESC LIMIT 2000",
                    ).use { stmt ->
                        stmt.setLong(1, sinceMs)
                        stmt.setLong(2, untilMs)
                        val rs = stmt.executeQuery()
                        buildList { while (rs.next()) add(rs.getString("artists")) }
                    }
            rows
                .flatMap { artists -> artists.split(", ").map { it.trim() }.filter { it.isNotBlank() } }
                .groupingBy { it }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .take(limit)
                .map { ArtistStat(it.key, it.value) }
        } catch (_: Exception) {
            emptyList()
        }

    fun clearHistory() {
        try {
            connection.createStatement().use { stmt ->
                stmt.execute("DELETE FROM play_history")
            }
        } catch (_: Exception) {
        }
    }

    fun getRecentHistorySince(
        sinceMs: Long,
        untilMs: Long = Long.MAX_VALUE,
        limit: Int = 2000,
    ): List<HistoryEntry> =
        try {
            connection
                .prepareStatement(
                    "SELECT id, song_id, title, artists, album, duration, thumbnail_url, played_at FROM play_history WHERE played_at >= ? AND played_at <= ? ORDER BY played_at DESC LIMIT ?",
                ).use { stmt ->
                    stmt.setLong(1, sinceMs)
                    stmt.setLong(2, untilMs)
                    stmt.setInt(3, limit)
                    val rs = stmt.executeQuery()
                    buildList {
                        while (rs.next()) {
                            add(
                                HistoryEntry(
                                    id = rs.getLong("id"),
                                    songId = rs.getString("song_id"),
                                    title = rs.getString("title"),
                                    artists = rs.getString("artists"),
                                    album = rs.getString("album"),
                                    duration = rs.getObject("duration") as? Long,
                                    thumbnailUrl = rs.getString("thumbnail_url"),
                                    playedAt = rs.getLong("played_at"),
                                ),
                            )
                        }
                    }
                }
        } catch (_: Exception) {
            emptyList()
        }

    fun getAlbumStats(
        limit: Int = 20,
        sinceMs: Long = 0L,
        untilMs: Long = Long.MAX_VALUE,
    ): List<AlbumStat> =
        try {
            connection
                .prepareStatement(
                    """
                    SELECT album, artists, thumbnail_url, COUNT(*) AS play_count
                    FROM play_history
                    WHERE played_at >= ? AND played_at <= ? AND album IS NOT NULL AND album != ''
                    GROUP BY album, artists
                    ORDER BY play_count DESC
                    LIMIT ?
                    """.trimIndent(),
                ).use { stmt ->
                    stmt.setLong(1, sinceMs)
                    stmt.setLong(2, untilMs)
                    stmt.setInt(3, limit)
                    val rs = stmt.executeQuery()
                    buildList {
                        while (rs.next()) {
                            add(
                                AlbumStat(
                                    name = rs.getString("album"),
                                    artists = rs.getString("artists"),
                                    thumbnailUrl = rs.getString("thumbnail_url"),
                                    playCount = rs.getInt("play_count"),
                                ),
                            )
                        }
                    }
                }
        } catch (_: Exception) {
            emptyList()
        }

    fun updateHistoryEntry(
        id: Long,
        title: String,
        artists: String,
        album: String?,
    ) {
        try {
            connection
                .prepareStatement(
                    "UPDATE play_history SET title = ?, artists = ?, album = ? WHERE id = ?",
                ).use { stmt ->
                    stmt.setString(1, title)
                    stmt.setString(2, artists)
                    stmt.setString(3, album)
                    stmt.setLong(4, id)
                    stmt.executeUpdate()
                }
        } catch (_: Exception) {
        }
    }

    fun deleteHistoryEntry(id: Long) {
        try {
            connection
                .prepareStatement(
                    "DELETE FROM play_history WHERE id = ?",
                ).use { stmt ->
                    stmt.setLong(1, id)
                    stmt.executeUpdate()
                }
        } catch (_: Exception) {
        }
    }

    fun getScrobblesPerDay(sinceMs: Long, untilMs: Long = Long.MAX_VALUE): Map<String, Int> =
        try {
            connection
                .prepareStatement(
                    """
                    SELECT strftime('%Y-%m-%d', played_at / 1000, 'unixepoch', 'localtime') AS day, COUNT(*) AS count
                    FROM play_history
                    WHERE played_at >= ? AND played_at <= ?
                    GROUP BY day
                    ORDER BY day ASC
                    """.trimIndent(),
                ).use { stmt ->
                    stmt.setLong(1, sinceMs)
                    stmt.setLong(2, untilMs)
                    val rs = stmt.executeQuery()
                    buildMap {
                        while (rs.next()) {
                            put(rs.getString("day"), rs.getInt("count"))
                        }
                    }
                }
        } catch (_: Exception) {
            emptyMap()
        }

    fun getScrobblesPerHour(sinceMs: Long, untilMs: Long = Long.MAX_VALUE): Map<Int, Int> =
        try {
            connection
                .prepareStatement(
                    """
                    SELECT CAST(strftime('%H', played_at / 1000, 'unixepoch', 'localtime') AS INTEGER) AS hour, COUNT(*) AS count
                    FROM play_history
                    WHERE played_at >= ? AND played_at <= ?
                    GROUP BY hour
                    ORDER BY hour ASC
                    """.trimIndent(),
                ).use { stmt ->
                    stmt.setLong(1, sinceMs)
                    stmt.setLong(2, untilMs)
                    val rs = stmt.executeQuery()
                    buildMap {
                        while (rs.next()) {
                            put(rs.getInt("hour"), rs.getInt("count"))
                        }
                    }
                }
        } catch (_: Exception) {
            emptyMap()
        }

    fun queueScrobble(
        track: String,
        artist: String,
        album: String?,
        albumArtist: String?,
        duration: Long?,
        timestamp: Long,
    ) {
        try {
            connection
                .prepareStatement(
                    "INSERT INTO scrobble_queue(track, artist, album, album_artist, duration, timestamp) VALUES (?, ?, ?, ?, ?, ?)",
                ).use { stmt ->
                    stmt.setString(1, track)
                    stmt.setString(2, artist)
                    stmt.setString(3, album)
                    stmt.setString(4, albumArtist)
                    stmt.setObject(5, duration)
                    stmt.setLong(6, timestamp)
                    stmt.executeUpdate()
                }
        } catch (_: Exception) {
        }
    }

    data class QueuedScrobble(
        val id: Long,
        val track: String,
        val artist: String,
        val album: String?,
        val albumArtist: String?,
        val duration: Long?,
        val timestamp: Long,
    )

    fun getQueuedScrobbles(): List<QueuedScrobble> =
        try {
            connection.createStatement().use { stmt ->
                val rs = stmt.executeQuery("SELECT id, track, artist, album, album_artist, duration, timestamp FROM scrobble_queue")
                buildList {
                    while (rs.next()) {
                        add(
                            QueuedScrobble(
                                id = rs.getLong("id"),
                                track = rs.getString("track"),
                                artist = rs.getString("artist"),
                                album = rs.getString("album"),
                                albumArtist = rs.getString("album_artist"),
                                duration = rs.getObject("duration") as? Long,
                                timestamp = rs.getLong("timestamp"),
                            ),
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }

    fun deleteQueuedScrobble(id: Long) {
        try {
            connection.prepareStatement("DELETE FROM scrobble_queue WHERE id = ?").use { stmt ->
                stmt.setLong(1, id)
                stmt.executeUpdate()
            }
        } catch (_: Exception) {
        }
    }
}
