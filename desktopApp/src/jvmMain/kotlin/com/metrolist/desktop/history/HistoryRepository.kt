package com.metrolist.desktop.history

import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.StoredHistoryPlay
import com.metrolist.shared.db.StoredHistoryRow
import com.metrolist.shared.db.estimateHistoryPlayedAtMs
import com.metrolist.shared.db.history
import com.metrolist.shared.db.historyAlbumPlays
import com.metrolist.shared.db.historyArtistPlays
import com.metrolist.shared.db.historyTotals
import com.metrolist.shared.db.importHistorySources
import com.metrolist.shared.db.recordHistoryPlay
import com.metrolist.shared.db.syncYouTubeHistory
import com.metrolist.shared.db.updateHistoryEntry
import com.metrolist.shared.db.visibleHistory
import com.metrolist.shared.db.withDatabaseTransaction
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.utils.XdgUtils
import kotlinx.coroutines.runBlocking
import org.koin.core.context.GlobalContext
import java.io.File
import java.nio.file.Files
import java.sql.DriverManager
import java.time.Instant
import java.time.ZoneId
import java.util.logging.Logger

// The original and its WAL remain recovery copies; only the ownerless queue is purged.
internal fun purgeLegacyScrobbleQueue(file: File) {
    if (!file.exists()) return
    DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}").use { db ->
        db.createStatement().use { it.execute("DROP TABLE IF EXISTS scrobble_queue") }
    }
}

internal fun purgeLegacyScrobbleQueues(
    activeFiles: List<File>,
    oldFile: File,
    xdgFile: File,
) {
    activeFiles.forEach(::purgeLegacyScrobbleQueue)
    val activePaths = activeFiles.map { it.canonicalPath }.toSet()
    listOf(oldFile, xdgFile).distinctBy { it.canonicalPath }.filterNot { it.canonicalPath in activePaths }.forEach { file ->
        try {
            purgeLegacyScrobbleQueue(file)
        } catch (e: Exception) {
            Logger.getLogger("HistoryRepository").warning("Failed to purge inactive history queue ${file.path}: ${e.message}")
        }
    }
}

// The old file can be a recovery copy with plays since deleted from the active XDG history.
internal fun activeLegacyHistoryFiles(
    oldFile: File,
    xdgFile: File,
): List<File> = listOf(xdgFile.takeIf(File::exists) ?: oldFile.takeIf(File::exists)).filterNotNull()

internal suspend fun MusicDatabase.initializeDesktopHistory(
    oldFile: File,
    xdgFile: File,
) {
    if (dao().historyImportEnabled() != false) {
        val sources = activeLegacyHistoryFiles(oldFile, xdgFile).map { it.canonicalPath to readLegacyHistory(it) }
        withDatabaseTransaction {
            if (dao().historyImportEnabled() != false) {
                importHistorySources(sources)
                dao().finishLegacyHistoryImport()
            }
        }
    }
    // Once Room owns the history, neither retained recovery file can prevent startup.
    purgeLegacyScrobbleQueues(emptyList(), oldFile, xdgFile)
}

internal fun readLegacyHistory(file: File): List<StoredHistoryPlay> {
    check(file.isFile) { "Legacy history source is not a regular file: $file" }
    val snapshotDir = Files.createTempDirectory("metrolist-history-import").toFile()
    val snapshot = File(snapshotDir, "snapshot.db")
    try {
        DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}").use { db ->
            db.createStatement().use { stmt ->
                stmt.execute("PRAGMA busy_timeout = 15000")
                stmt.execute("VACUUM INTO '${snapshot.absolutePath.replace("'", "''")}'")
            }
        }
        return DriverManager.getConnection("jdbc:sqlite:${snapshot.absolutePath}").use { db ->
            db.createStatement().use { stmt ->
                check(stmt.executeQuery("PRAGMA integrity_check").use { it.next() && it.getString(1) == "ok" })
                val columns =
                    stmt.executeQuery("PRAGMA table_info(play_history)").use { rs ->
                        buildSet { while (rs.next()) add(rs.getString("name")) }
                    }
                check(
                    columns.containsAll(setOf("id", "song_id", "title", "artists", "played_at", "thumbnail_url")),
                ) { "Unsupported legacy history schema" }

                fun column(
                    name: String,
                    default: String = "NULL",
                ) = if (name in columns) name else "$default AS $name"
                stmt
                    .executeQuery(
                        "SELECT id, song_id, title, artists, ${column(
                            "album",
                        )}, ${column(
                            "duration",
                        )}, thumbnail_url, played_at, ${column(
                            "source",
                            "'LOCAL'",
                        )}, ${column("remote_feedback_token")}, ${column("remote_synced", "0")} FROM play_history ORDER BY id",
                    ).use { rs ->
                        buildList {
                            while (rs.next()) {
                                val songId = rs.getString("song_id")
                                check(!songId.isNullOrBlank()) { "Invalid legacy history song ID" }
                                add(
                                    StoredHistoryPlay(
                                        rs.getLong("id"),
                                        songId,
                                        rs.getString("title"),
                                        rs.getString("artists"),
                                        rs.getString("album"),
                                        (rs.getObject("duration") as? Number)?.toLong(),
                                        rs.getString("thumbnail_url"),
                                        rs.getLong("played_at"),
                                        rs.getString("source"),
                                        rs.getString("remote_feedback_token"),
                                        rs.getInt("remote_synced") != 0,
                                    ),
                                )
                            }
                        }
                    }
            }
        }
    } finally {
        snapshotDir.deleteRecursively()
    }
}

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
    val playTimeMs: Long?,
)

internal fun StoredHistoryRow.toHistoryEntry() =
    HistoryEntry(id, songId, title, artists, album, duration, thumbnailUrl, playedAt, source, remoteFeedbackToken, playTimeMs)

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
    private val oldFile get() = File(System.getProperty("user.home"), ".metrolist/history.db")
    private val xdgFile get() = File(XdgUtils.getXdgDataHome(), "metrolist/history.db")
    private val database get() = GlobalContext.get().get<MusicDatabase>()
    private var initialized = false

    @Synchronized fun initialize() {
        if (initialized) return
        runBlocking { database.initializeDesktopHistory(oldFile, xdgFile) }
        initialized = true
    }

    private fun rows(): List<StoredHistoryRow> {
        initialize()
        return runBlocking { database.history() }.visibleHistory()
    }

    @Synchronized fun recordPlay(
        song: SongItem,
        playedAt: Long = System.currentTimeMillis(),
        source: String = "LOCAL",
        remoteFeedbackToken: String? = null,
        remoteSynced: Boolean = false,
        playTimeMs: Long? = null,
    ) {
        initialize()
        runBlocking { database.recordHistoryPlay(song, playedAt, source, remoteFeedbackToken, remoteSynced, playTimeMs) }
    }

    @Synchronized fun getRecentHistory(limit: Int = 50): List<HistoryEntry> = rows().take(limit).map(StoredHistoryRow::toHistoryEntry)

    @Synchronized fun getRecentHistorySince(
        sinceMs: Long,
        untilMs: Long = Long.MAX_VALUE,
        limit: Int = 2000,
    ): List<HistoryEntry> = rows().filter { it.playedAt in sinceMs..untilMs }.take(limit).map(StoredHistoryRow::toHistoryEntry)

    @Synchronized fun getHistoryTotals(
        sinceMs: Long,
        untilMs: Long = Long.MAX_VALUE,
    ) = rows().historyTotals(sinceMs, untilMs)

    @Synchronized fun getMostPlayed(
        limit: Int = 20,
        sinceMs: Long = 0,
        untilMs: Long = Long.MAX_VALUE,
    ): List<HistoryStat> =
        rows()
            .filter { it.playedAt in sinceMs..untilMs }
            .groupBy { it.songId }
            .values
            .map { plays ->
                plays.maxBy { it.playedAt }.let {
                    HistoryStat(
                        it.songId,
                        it.title,
                        it.artists,
                        it.album,
                        it.thumbnailUrl,
                        plays.size,
                        it.playedAt,
                    )
                }
            }.sortedWith(compareByDescending<HistoryStat> { it.playCount }.thenByDescending { it.lastPlayedAt })
            .take(limit)

    @Synchronized fun getArtistStats(
        limit: Int = 20,
        sinceMs: Long = 0,
        untilMs: Long = Long.MAX_VALUE,
    ): List<ArtistStat> =
        rows()
            .filter { it.playedAt in sinceMs..untilMs }
            .take(2000)
            .historyArtistPlays()
            .entries
            .sortedByDescending { it.value.size }
            .take(limit)
            .map { ArtistStat(it.key, it.value.size) }

    @Synchronized fun getAlbumStats(
        limit: Int = 20,
        sinceMs: Long = 0,
        untilMs: Long = Long.MAX_VALUE,
    ): List<AlbumStat> =
        rows()
            .filter { it.playedAt in sinceMs..untilMs }
            .historyAlbumPlays()
            .sortedByDescending { it.size }
            .take(limit)
            .map { plays ->
                plays.first().let { AlbumStat(requireNotNull(it.album), it.artists, it.thumbnailUrl, plays.size) }
            }

    @Synchronized fun getScrobblesPerDay(
        sinceMs: Long,
        untilMs: Long = Long.MAX_VALUE,
    ): Map<String, Int> =
        rows()
            .filter {
                it.playedAt in sinceMs..untilMs
            }.groupingBy {
                Instant
                    .ofEpochMilli(it.playedAt)
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate()
                    .toString()
            }.eachCount()
            .toSortedMap()

    @Synchronized fun getScrobblesPerHour(
        sinceMs: Long,
        untilMs: Long = Long.MAX_VALUE,
    ): Map<Int, Int> =
        rows()
            .filter {
                it.playedAt in sinceMs..untilMs
            }.groupingBy { Instant.ofEpochMilli(it.playedAt).atZone(ZoneId.systemDefault()).hour }
            .eachCount()
            .toSortedMap()

    @Synchronized fun updateHistoryEntry(
        id: Long,
        title: String,
        artists: String,
        album: String?,
    ) {
        initialize()
        runBlocking { database.updateHistoryEntry(id, title, artists, album) }
    }

    @Synchronized fun deleteHistoryEntry(id: Long) {
        initialize()
        runBlocking {
            database
                .dao()
                .historyRows()
                .firstOrNull { it.event.id == id }
                ?.let { database.dao().delete(it.event) }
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
        initialize()
        val entries = database.history().filter { it.id in ids }
        if (deleteRemote) {
            GlobalYouTubeRepository.instance.removeHistoryItems(
                entries
                    .mapNotNull {
                        it.remoteFeedbackToken?.takeIf(String::isNotBlank)
                    }.distinct(),
            )
        }
        database.withDatabaseTransaction {
            database.dao().historyRows().filter { it.event.id in ids }.forEach {
                database.dao().delete(
                    it.event,
                )
            }
        }
    }

    suspend fun syncFromYouTubeHistory() {
        initialize()
        database.syncYouTubeHistory { text, index -> estimateHistoryPlayedAtMs(text, index, System.currentTimeMillis()) }
    }

    @Synchronized fun clearQueuedScrobbles() {
        initialize()
        purgeLegacyScrobbleQueues(emptyList(), oldFile, xdgFile)
    }
}
