/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.utils

import com.metrolist.shared.api.YouTubeHistoryEntry
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.state.GlobalYouTubeRepository
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.sql.SQLException

data class HistoryEntry(
    val id: Long,
    val songId: String,
    val title: String,
    val artists: String,
    val album: String?,
    val duration: Long?,
    val thumbnailUrl: String?,
    val playedAt: Long,
    val source: String,
    val remoteFeedbackToken: String?,
)

data class HistoryStat(
    val songId: String,
    val title: String,
    val artists: String,
    val album: String?,
    val thumbnailUrl: String?,
    val playCount: Int,
    val watchMs: Long,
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
    private data class SqlFilter(
        val sql: String,
        val args: List<Any?> = emptyList(),
    )

    private val dbFile: File by lazy {
        val oldDir = File(System.getProperty("user.home"), ".metrolist")
        val oldFile = File(oldDir, "history.db")

        val newDir = File(XdgUtils.getXdgDataHome(), "metrolist")
        val newFile = File(newDir, "history.db")

        if (oldFile.exists() && !newFile.exists()) {
            newDir.mkdirs()
            val tempFile = File(newDir, ".history.db.migrating")
            Files.deleteIfExists(tempFile.toPath())
            DriverManager.getConnection("jdbc:sqlite:${oldFile.absolutePath}").use { legacy ->
                legacy.createStatement().use { statement ->
                    statement.executeQuery("PRAGMA wal_checkpoint(TRUNCATE)").use { result ->
                        check(result.next() && result.getInt(1) == 0) { "Legacy history WAL checkpoint was busy" }
                    }
                    val destination = tempFile.absolutePath.replace("'", "''")
                    statement.execute("VACUUM INTO '$destination'")
                }
            }
            DriverManager.getConnection("jdbc:sqlite:${tempFile.absolutePath}").use { migrated ->
                check(
                    migrated.createStatement().use {
                        it.executeQuery("PRAGMA integrity_check").use { result ->
                            result.next() &&
                                result.getString(1) == "ok"
                        }
                    },
                ) {
                    "Legacy history database failed integrity check"
                }
            }
            try {
                Files.move(tempFile.toPath(), newFile.toPath(), StandardCopyOption.ATOMIC_MOVE)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(tempFile.toPath(), newFile.toPath())
            }
            listOf(oldFile, File(oldFile.path + "-wal"), File(oldFile.path + "-shm")).forEach { legacyFile ->
                check(
                    !legacyFile.exists() || legacyFile.delete(),
                ) { "Migrated history database but could not delete ${legacyFile.absolutePath}" }
            }
        }

        if (!newFile.exists()) {
            newDir.mkdirs()
        }
        newFile
    }

    private val connectionDelegate =
        lazy {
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
                            played_at INTEGER NOT NULL,
                            source TEXT NOT NULL DEFAULT 'LOCAL',
                            remote_feedback_token TEXT,
                            remote_synced INTEGER NOT NULL DEFAULT 0,
                            play_time_ms INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent(),
                    )
                    stmt.execute(
                        """
                        CREATE TABLE IF NOT EXISTS scrobble_queue (
                            id INTEGER PRIMARY KEY AUTOINCREMENT,
                            track TEXT NOT NULL,
                            artist TEXT NOT NULL,
                            album TEXT,
                            album_artist TEXT,
                            duration INTEGER,
                            timestamp INTEGER NOT NULL
                        )
                        """.trimIndent(),
                    )
                    val columns =
                        stmt.executeQuery("PRAGMA table_info(play_history)").use { result ->
                            buildSet { while (result.next()) add(result.getString("name")) }
                        }
                    if ("album" !in columns) stmt.execute("ALTER TABLE play_history ADD COLUMN album TEXT")
                    if ("duration" !in columns) stmt.execute("ALTER TABLE play_history ADD COLUMN duration INTEGER")
                    if ("source" !in columns) stmt.execute("ALTER TABLE play_history ADD COLUMN source TEXT NOT NULL DEFAULT 'LOCAL'")
                    if ("remote_feedback_token" !in columns) stmt.execute("ALTER TABLE play_history ADD COLUMN remote_feedback_token TEXT")
                    if ("remote_synced" !in
                        columns
                    ) {
                        stmt.execute("ALTER TABLE play_history ADD COLUMN remote_synced INTEGER NOT NULL DEFAULT 0")
                    }
                    if ("play_time_ms" !in columns) {
                        stmt.execute("ALTER TABLE play_history ADD COLUMN play_time_ms INTEGER NOT NULL DEFAULT 0")
                    }
                    stmt.execute("CREATE INDEX IF NOT EXISTS idx_played_at ON play_history(played_at)")
                    stmt.execute("CREATE INDEX IF NOT EXISTS idx_song_id   ON play_history(song_id)")
                    stmt.execute("CREATE UNIQUE INDEX IF NOT EXISTS idx_remote_feedback_token ON play_history(remote_feedback_token)")
                }
            }
        }
    private val connection: Connection by connectionDelegate

    private fun visibleHistoryFilter(): SqlFilter {
        val clauses = mutableListOf<String>()
        val args = mutableListOf<Any?>()

        val songIds = BlockedContent.songIds().toList()
        if (songIds.isNotEmpty()) {
            clauses += "song_id NOT IN (${List(songIds.size) { "?" }.joinToString(",")})"
            args.addAll(songIds)
        }

        BlockedContent.artists().map { it.name }.filter { it.isNotBlank() }.forEach { artistName ->
            clauses += "artists NOT LIKE ?"
            args += "%$artistName%"
        }

        return SqlFilter(
            sql = clauses.takeIf { it.isNotEmpty() }?.joinToString(prefix = " AND ", separator = " AND ").orEmpty(),
            args = args,
        )
    }

    private fun PreparedStatement.bindArgs(
        args: List<Any?>,
        startIndex: Int = 1,
    ): Int {
        var index = startIndex
        args.forEach { arg ->
            setObject(index, arg)
            index++
        }
        return index
    }

    @Synchronized fun recordPlay(
        song: SongItem,
        playedAt: Long = System.currentTimeMillis(),
        source: String = "LOCAL",
        remoteFeedbackToken: String? = null,
        remoteSynced: Boolean = false,
        playTimeMs: Long = 0,
    ) {
        try {
            connection
                .prepareStatement(
                    "INSERT OR IGNORE INTO play_history(song_id, title, artists, album, duration, thumbnail_url, played_at, source, remote_feedback_token, remote_synced, play_time_ms) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                ).use { stmt ->
                    stmt.setString(1, song.id)
                    stmt.setString(2, song.title)
                    stmt.setString(3, song.artists.joinToString(", ") { it.name })
                    stmt.setString(4, song.album?.name)
                    stmt.setObject(5, song.duration)
                    stmt.setString(6, song.thumbnail)
                    stmt.setLong(7, playedAt)
                    stmt.setString(8, source)
                    stmt.setString(9, remoteFeedbackToken)
                    stmt.setInt(10, if (remoteSynced) 1 else 0)
                    stmt.setLong(11, playTimeMs.coerceAtLeast(0))
                    stmt.executeUpdate()
                }

            connection.createStatement().use { stmt ->
                stmt.execute(
                    "DELETE FROM play_history WHERE id NOT IN (SELECT id FROM play_history ORDER BY played_at DESC LIMIT 5000)",
                )
            }
        } catch (e: SQLException) {
            throw IllegalStateException("Failed to record play", e)
        }
    }

    @Synchronized fun getRecentHistory(limit: Int = 50): List<HistoryEntry> =
        try {
            val filter = visibleHistoryFilter()
            connection
                .prepareStatement(
                    "SELECT id, song_id, title, artists, album, duration, thumbnail_url, played_at, source, remote_feedback_token FROM play_history WHERE 1 = 1 ${filter.sql} ORDER BY played_at DESC LIMIT ?",
                ).use { stmt ->
                    val nextIndex = stmt.bindArgs(filter.args)
                    stmt.setInt(nextIndex, limit)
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
                                    duration = (rs.getObject("duration") as? Number)?.toLong(),
                                    thumbnailUrl = rs.getString("thumbnail_url"),
                                    playedAt = rs.getLong("played_at"),
                                    source = rs.getString("source") ?: "LOCAL",
                                    remoteFeedbackToken = rs.getString("remote_feedback_token"),
                                ),
                            )
                        }
                    }
                }
        } catch (e: SQLException) {
            throw IllegalStateException("Failed to read recent history", e)
        }

    @Synchronized fun getMostPlayed(
        limit: Int = 20,
        sinceMs: Long = 0L,
        untilMs: Long = Long.MAX_VALUE,
    ): List<HistoryStat> =
        try {
            val filter = visibleHistoryFilter()
            connection
                .prepareStatement(
                    """
                    SELECT song_id, title, artists, album, thumbnail_url,
                           COUNT(*) AS play_count, COALESCE(SUM(play_time_ms), 0) AS watch_ms,
                           MAX(played_at) AS last_played
                    FROM play_history
                    WHERE played_at >= ? AND played_at <= ? ${filter.sql}
                    GROUP BY song_id
                    ORDER BY play_count DESC, last_played DESC
                    LIMIT ?
                    """.trimIndent(),
                ).use { stmt ->
                    stmt.setLong(1, sinceMs)
                    stmt.setLong(2, untilMs)
                    val nextIndex = stmt.bindArgs(filter.args, 3)
                    stmt.setInt(nextIndex, limit)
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
                                    watchMs = rs.getLong("watch_ms"),
                                    lastPlayedAt = rs.getLong("last_played"),
                                ),
                            )
                        }
                    }
                }
        } catch (e: SQLException) {
            throw IllegalStateException("Failed to read most-played history", e)
        }

    @Synchronized fun getArtistStats(
        limit: Int = 20,
        sinceMs: Long = 0L,
        untilMs: Long = Long.MAX_VALUE,
    ): List<ArtistStat> =
        try {
            val filter = visibleHistoryFilter()
            val rows =
                connection
                    .prepareStatement(
                        "SELECT artists FROM play_history WHERE played_at >= ? AND played_at <= ? ${filter.sql} ORDER BY played_at DESC LIMIT 2000",
                    ).use { stmt ->
                        stmt.setLong(1, sinceMs)
                        stmt.setLong(2, untilMs)
                        stmt.bindArgs(filter.args, 3)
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
        } catch (e: SQLException) {
            throw IllegalStateException("Failed to read artist history", e)
        }

    @Synchronized fun getRecentHistorySince(
        sinceMs: Long,
        untilMs: Long = Long.MAX_VALUE,
        limit: Int = 2000,
    ): List<HistoryEntry> =
        try {
            val filter = visibleHistoryFilter()
            connection
                .prepareStatement(
                    "SELECT id, song_id, title, artists, album, duration, thumbnail_url, played_at, source, remote_feedback_token FROM play_history WHERE played_at >= ? AND played_at <= ? ${filter.sql} ORDER BY played_at DESC LIMIT ?",
                ).use { stmt ->
                    stmt.setLong(1, sinceMs)
                    stmt.setLong(2, untilMs)
                    val nextIndex = stmt.bindArgs(filter.args, 3)
                    stmt.setInt(nextIndex, limit)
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
                                    duration = (rs.getObject("duration") as? Number)?.toLong(),
                                    thumbnailUrl = rs.getString("thumbnail_url"),
                                    playedAt = rs.getLong("played_at"),
                                    source = rs.getString("source") ?: "LOCAL",
                                    remoteFeedbackToken = rs.getString("remote_feedback_token"),
                                ),
                            )
                        }
                    }
                }
        } catch (e: SQLException) {
            throw IllegalStateException("Failed to read history range", e)
        }

    suspend fun syncFromYouTubeHistory() {
        val repository = GlobalYouTubeRepository.instance
        if (!repository.isHistorySyncEnabled()) return
        val now = System.currentTimeMillis()
        if (now - lastYouTubeHistorySyncAtMs < YOUTUBE_HISTORY_SYNC_INTERVAL_MS) return
        lastYouTubeHistorySyncAtMs = now

        repository.getHistory().forEachIndexed { index, entry ->
            importYouTubeHistoryEntry(entry, index)
        }
    }

    @Synchronized fun getAlbumStats(
        limit: Int = 20,
        sinceMs: Long = 0L,
        untilMs: Long = Long.MAX_VALUE,
    ): List<AlbumStat> =
        try {
            val filter = visibleHistoryFilter()
            connection
                .prepareStatement(
                    """
                    SELECT album, artists, thumbnail_url, COUNT(*) AS play_count
                    FROM play_history
                    WHERE played_at >= ? AND played_at <= ? ${filter.sql} AND album IS NOT NULL AND album != ''
                    GROUP BY album, artists
                    ORDER BY play_count DESC
                    LIMIT ?
                    """.trimIndent(),
                ).use { stmt ->
                    stmt.setLong(1, sinceMs)
                    stmt.setLong(2, untilMs)
                    val nextIndex = stmt.bindArgs(filter.args, 3)
                    stmt.setInt(nextIndex, limit)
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
        } catch (e: SQLException) {
            throw IllegalStateException("Failed to read album history", e)
        }

    @Synchronized fun updateHistoryEntry(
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
        } catch (e: SQLException) {
            throw IllegalStateException("Failed to update history entry", e)
        }
    }

    @Synchronized fun deleteHistoryEntry(id: Long) {
        try {
            connection
                .prepareStatement(
                    "DELETE FROM play_history WHERE id = ?",
                ).use { stmt ->
                    stmt.setLong(1, id)
                    stmt.executeUpdate()
                }
        } catch (e: SQLException) {
            throw IllegalStateException("Failed to delete history entry", e)
        }
    }

    suspend fun deleteHistoryEntry(
        id: Long,
        deleteRemote: Boolean,
    ) = deleteHistoryEntries(setOf(id), deleteRemote)

    suspend fun deleteHistoryEntries(
        ids: Set<Long>,
        deleteRemote: Boolean,
    ) {
        if (ids.isEmpty()) return
        val idList = ids.toList()
        val placeholders = List(idList.size) { "?" }.joinToString(",")
        if (deleteRemote) {
            val tokens =
                synchronized(this) {
                    try {
                        connection
                            .prepareStatement("SELECT remote_feedback_token FROM play_history WHERE id IN ($placeholders)")
                            .use { stmt ->
                                idList.forEachIndexed { index, id -> stmt.setLong(index + 1, id) }
                                val result = stmt.executeQuery()
                                buildList {
                                    while (result.next()) result.getString(1)?.takeIf(String::isNotBlank)?.let(::add)
                                }.distinct()
                            }
                    } catch (e: SQLException) {
                        throw IllegalStateException("Failed to read remote history tokens", e)
                    }
                }
            GlobalYouTubeRepository.instance.removeHistoryItems(tokens)
        }
        synchronized(this) {
            try {
                connection.prepareStatement("DELETE FROM play_history WHERE id IN ($placeholders)").use { stmt ->
                    idList.forEachIndexed { index, id -> stmt.setLong(index + 1, id) }
                    stmt.executeUpdate()
                }
            } catch (e: SQLException) {
                throw IllegalStateException("Failed to delete history entries", e)
            }
        }
    }

    private fun importYouTubeHistoryEntry(
        entry: YouTubeHistoryEntry,
        index: Int,
    ) {
        val song = entry.song
        if (song.id.isBlank()) return
        val playedAt = estimatePlayedAtMs(entry.playedText, index)
        if (entry.playedText.isNotBlank() && updateImportedEntryIfPresent(entry.feedbackToken, playedAt, song.duration)) return
        if (hasImportedEntry(song.id, entry.feedbackToken, playedAt)) return

        recordPlay(
            song = song,
            playedAt = playedAt,
            source = "YOUTUBE",
            remoteFeedbackToken = entry.feedbackToken,
            remoteSynced = true,
        )
    }

    @Synchronized private fun hasImportedEntry(
        songId: String,
        feedbackToken: String?,
        playedAt: Long,
    ): Boolean {
        return try {
            if (!feedbackToken.isNullOrBlank()) {
                connection.prepareStatement("SELECT COUNT(*) FROM play_history WHERE remote_feedback_token = ?").use { stmt ->
                    stmt.setString(1, feedbackToken)
                    val rs = stmt.executeQuery()
                    if (rs.next() && rs.getInt(1) > 0) return true
                }
            }
            val dayStart = playedAt - (playedAt % DAY_MS)
            connection
                .prepareStatement(
                    "SELECT COUNT(*) FROM play_history WHERE source = 'YOUTUBE' AND song_id = ? AND played_at >= ? AND played_at < ?",
                ).use { stmt ->
                    stmt.setString(1, songId)
                    stmt.setLong(2, dayStart)
                    stmt.setLong(3, dayStart + DAY_MS)
                    val rs = stmt.executeQuery()
                    rs.next() && rs.getInt(1) > 0
                }
        } catch (e: SQLException) {
            throw IllegalStateException("Failed to find imported history entry", e)
        }
    }

    @Synchronized private fun updateImportedEntryIfPresent(
        feedbackToken: String?,
        playedAt: Long,
        duration: Long?,
    ): Boolean {
        if (feedbackToken.isNullOrBlank()) return false
        return try {
            connection.prepareStatement("SELECT id FROM play_history WHERE remote_feedback_token = ?").use { select ->
                select.setString(1, feedbackToken)
                val rs = select.executeQuery()
                if (!rs.next()) return false
                val id = rs.getLong(1)
                connection
                    .prepareStatement(
                        "UPDATE play_history SET played_at = ?, duration = ?, source = 'YOUTUBE', remote_synced = 1 WHERE id = ?",
                    ).use { update ->
                        update.setLong(1, playedAt)
                        update.setObject(2, duration)
                        update.setLong(3, id)
                        update.executeUpdate()
                    }
                true
            }
        } catch (e: SQLException) {
            throw IllegalStateException("Failed to update imported history entry", e)
        }
    }

    @Synchronized private fun remoteFeedbackTokenForEntry(id: Long): String? =
        try {
            connection.prepareStatement("SELECT remote_feedback_token FROM play_history WHERE id = ?").use { stmt ->
                stmt.setLong(1, id)
                val rs = stmt.executeQuery()
                if (rs.next()) rs.getString(1) else null
            }
        } catch (e: SQLException) {
            throw IllegalStateException("Failed to read remote feedback token", e)
        }

    private fun estimatePlayedAtMs(
        playedText: String,
        index: Int,
    ): Long {
        val now = System.currentTimeMillis()
        val lower = playedText.lowercase()
        val count = Regex("""\d+""").find(lower)?.value?.toLongOrNull() ?: 1L
        val base =
            when {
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

    @Synchronized fun getScrobblesPerDay(
        sinceMs: Long,
        untilMs: Long = Long.MAX_VALUE,
    ): Map<String, Int> =
        try {
            val filter = visibleHistoryFilter()
            connection
                .prepareStatement(
                    """
                    SELECT strftime('%Y-%m-%d', played_at / 1000, 'unixepoch', 'localtime') AS day, COUNT(*) AS count
                    FROM play_history
                    WHERE played_at >= ? AND played_at <= ? ${filter.sql}
                    GROUP BY day
                    ORDER BY day ASC
                    """.trimIndent(),
                ).use { stmt ->
                    stmt.setLong(1, sinceMs)
                    stmt.setLong(2, untilMs)
                    stmt.bindArgs(filter.args, 3)
                    val rs = stmt.executeQuery()
                    buildMap {
                        while (rs.next()) {
                            put(rs.getString("day"), rs.getInt("count"))
                        }
                    }
                }
        } catch (e: SQLException) {
            throw IllegalStateException("Failed to read daily scrobbles", e)
        }

    @Synchronized fun getScrobblesPerHour(
        sinceMs: Long,
        untilMs: Long = Long.MAX_VALUE,
    ): Map<Int, Int> =
        try {
            val filter = visibleHistoryFilter()
            connection
                .prepareStatement(
                    """
                    SELECT CAST(strftime('%H', played_at / 1000, 'unixepoch', 'localtime') AS INTEGER) AS hour, COUNT(*) AS count
                    FROM play_history
                    WHERE played_at >= ? AND played_at <= ? ${filter.sql}
                    GROUP BY hour
                    ORDER BY hour ASC
                    """.trimIndent(),
                ).use { stmt ->
                    stmt.setLong(1, sinceMs)
                    stmt.setLong(2, untilMs)
                    stmt.bindArgs(filter.args, 3)
                    val rs = stmt.executeQuery()
                    buildMap {
                        while (rs.next()) {
                            put(rs.getInt("hour"), rs.getInt("count"))
                        }
                    }
                }
        } catch (e: SQLException) {
            throw IllegalStateException("Failed to read hourly scrobbles", e)
        }

    @Synchronized fun queueScrobble(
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
        } catch (e: SQLException) {
            throw IllegalStateException("Failed to queue scrobble", e)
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

    @Synchronized fun getQueuedScrobbles(): List<QueuedScrobble> =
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
                                duration = (rs.getObject("duration") as? Number)?.toLong(),
                                timestamp = rs.getLong("timestamp"),
                            ),
                        )
                    }
                }
            }
        } catch (e: SQLException) {
            throw IllegalStateException("Failed to read queued scrobbles", e)
        }

    @Synchronized fun deleteQueuedScrobble(id: Long) {
        try {
            connection.prepareStatement("DELETE FROM scrobble_queue WHERE id = ?").use { stmt ->
                stmt.setLong(1, id)
                stmt.executeUpdate()
            }
        } catch (e: SQLException) {
            throw IllegalStateException("Failed to delete queued scrobble", e)
        }
    }

    @Synchronized fun clearQueuedScrobbles() {
        try {
            connection.createStatement().use { it.executeUpdate("DELETE FROM scrobble_queue") }
        } catch (e: SQLException) {
            throw IllegalStateException("Failed to clear queued scrobbles", e)
        }
    }

    @Synchronized
    fun close() {
        if (connectionDelegate.isInitialized() && !connection.isClosed) connection.close()
    }

    private const val DAY_MS = 86_400_000L
    private const val YOUTUBE_HISTORY_SYNC_INTERVAL_MS = 5 * 60 * 1000L
    private var lastYouTubeHistorySyncAtMs = 0L
}
