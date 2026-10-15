package com.metrolist.shared.db

import androidx.room.deferredTransaction
import androidx.room.useReaderConnection
import com.metrolist.shared.api.YouTubeHistoryEntry
import com.metrolist.shared.db.daos.HistoryRow
import com.metrolist.shared.db.entities.Event
import com.metrolist.shared.db.entities.HistoryProvenance
import com.metrolist.shared.db.entities.HistorySnapshot
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.time.Clock
import kotlin.time.Instant

data class StoredHistoryPlay(
    val legacyId: Long,
    val songId: String,
    val title: String,
    val artists: String,
    val album: String?,
    val duration: Long?,
    val thumbnailUrl: String?,
    val playedAt: Long,
    val source: String,
    val remoteFeedbackToken: String?,
    val remoteSynced: Boolean,
)

data class StoredHistoryRow(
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
    val artistNames: List<String>? = null,
    val albumId: String? = null,
)

data class HistoryTotals(
    val playCount: Int,
    val playTimeMs: Long,
)

private fun Long.historyTimestamp() = Instant.fromEpochMilliseconds(this).toLocalDateTime(TimeZone.UTC)

private val historySyncMutex = Mutex()
private var lastHistorySyncMs = 0L
private const val HISTORY_DAY_MS = 86_400_000L

// Quoted JSON elements have exact boundaries; older display-only snapshots are indivisible credits.
const val HISTORY_SNAPSHOT_ARTIST_MATCH_SQL =
    "((blocked_snapshot.artistNamesJson IS NOT NULL AND instr(lower(blocked_snapshot.artistNamesJson), lower(?)) > 0) " +
        "OR (blocked_snapshot.artistNamesJson IS NULL AND lower(trim(blocked_snapshot.artists)) = lower(trim(?))))"

internal class HistorySyncIndex(
    rows: List<StoredHistoryRow>,
) {
    private val tokens = mutableMapOf<String, StoredHistoryRow>()
    private val days = mutableMapOf<Pair<String, Long>, Int>()

    init {
        rows.forEach(::add)
    }

    fun find(token: String?): StoredHistoryRow? = token?.let(tokens::get)

    fun containsDay(
        songId: String,
        playedAt: Long,
    ): Boolean = (songId to playedAt / HISTORY_DAY_MS) in days

    fun add(row: StoredHistoryRow) {
        row.remoteFeedbackToken?.let { token ->
            val previous = tokens[token]
            if (previous == null || (previous.playTimeMs != null && row.playTimeMs == null) || previous.id == row.id) tokens[token] = row
        }
        if (row.source == "YOUTUBE") {
            val key = row.songId to row.playedAt / HISTORY_DAY_MS
            days[key] = (days[key] ?: 0) + 1
        }
    }

    fun update(
        row: StoredHistoryRow,
        playedAt: Long,
    ) {
        if (row.source == "YOUTUBE") {
            val key = row.songId to row.playedAt / HISTORY_DAY_MS
            val count = days.getValue(key) - 1
            if (count == 0) days.remove(key) else days[key] = count
        }
        add(row.copy(playedAt = playedAt, source = "YOUTUBE"))
    }
}

suspend fun MusicDatabase.syncYouTubeHistory(estimate: (String, Int) -> Long?) {
    historySyncMutex.withLock {
        val repository = GlobalYouTubeRepository.instance
        if (!repository.isHistorySyncEnabled()) return
        val now = Clock.System.now().toEpochMilliseconds()
        if (now - lastHistorySyncMs < 5 * 60_000L) return
        val result = repository.getHistoryResult()
        val known = HistorySyncIndex(history())
        result.entries.forEachIndexed { index, entry -> applyYouTubeHistoryEntry(entry, estimate(entry.playedText, index), known) }
        if (result.complete) lastHistorySyncMs = Clock.System.now().toEpochMilliseconds()
    }
}

internal suspend fun MusicDatabase.applyYouTubeHistoryEntry(
    entry: YouTubeHistoryEntry,
    playedAt: Long?,
    known: HistorySyncIndex? = null,
) {
    if (entry.song.id.isBlank() || playedAt == null || playedAt <= 0L) return
    val rows = known ?: HistorySyncIndex(history())
    val existing = rows.find(entry.feedbackToken)
    if (existing != null && entry.playedText.isNotBlank()) {
        dao().updateHistoryTimestamp(existing.id, playedAt.historyTimestamp())
        rows.update(existing, playedAt)
        return
    }
    if (existing != null || rows.containsDay(entry.song.id, playedAt)) return
    val id = recordHistoryPlay(entry.song, playedAt, "YOUTUBE", entry.feedbackToken, remoteSynced = true) ?: return
    rows.add(
        StoredHistoryRow(
            id,
            entry.song.id,
            entry.song.title,
            entry.song.artists.joinToString(", ") {
                it.name
            },
            entry.song.album?.name,
            entry.song.duration,
            entry.song.thumbnail,
            playedAt,
            "YOUTUBE",
            entry.feedbackToken,
            null,
        ),
    )
}

suspend fun MusicDatabase.importHistorySources(
    sources: List<Pair<String, List<StoredHistoryPlay>>>,
    afterInsert: (suspend (Int) -> Unit)? = null,
) {
    withDatabaseTransaction {
        val dao = dao()
        check(dao.historyImportEnabled() != false) { "Legacy history import is disabled for this restored backup" }
        var index = 0
        sources.forEach { (source, plays) ->
            plays.forEach { play ->
                if (dao.historyProvenance(source, play.legacyId) != null) return@forEach
                val copied = dao.copiedHistoryProvenance(source, play.legacyId, play.songId, play.playedAt, play.remoteFeedbackToken)
                val eventId =
                    if (copied != null) {
                        // Later sources (the active XDG copy) own edits to an otherwise identical play.
                        copied.eventId?.let {
                            dao.updateCopiedHistoryEvent(it, play.playedAt.historyTimestamp(), play.source, play.remoteSynced)
                            dao.insert(
                                HistorySnapshot(
                                    it,
                                    play.title,
                                    play.artists,
                                    play.album,
                                    play.duration,
                                    play.thumbnailUrl,
                                    play.remoteFeedbackToken,
                                    Json.encodeToString(listOf(play.artists.trim()).filter(String::isNotBlank)),
                                ),
                            )
                        }
                        copied.eventId
                    } else {
                        if (dao.getSongById(play.songId) == null) {
                            dao.upsertHistorySong(
                                SongItem(
                                    id = play.songId,
                                    title = play.title,
                                    thumbnail = play.thumbnailUrl,
                                    // The legacy display string has no boundaries for artist names containing commas.
                                    artists =
                                        play.artists
                                            .takeIf(String::isNotBlank)
                                            ?.let { listOf(ArtistTiny(null, it)) }
                                            .orEmpty(),
                                    album = play.album?.let { AlbumTiny(null, it) },
                                    duration = play.duration,
                                ),
                            )
                        }
                        val token = play.remoteFeedbackToken?.takeIf { dao.eventIdForToken(it) == null }
                        val inserted =
                            dao.insert(
                                Event(
                                    songId = play.songId,
                                    timestamp = play.playedAt.historyTimestamp(),
                                    playTime = 0,
                                    playTimeKnown = false,
                                    source = play.source,
                                    remoteFeedbackToken = token,
                                    remoteSynced = play.remoteSynced,
                                ),
                            )
                        check(inserted > 0) { "Failed to import history event" }
                        dao.insert(
                            HistorySnapshot(
                                inserted,
                                play.title,
                                play.artists,
                                play.album,
                                play.duration,
                                play.thumbnailUrl,
                                play.remoteFeedbackToken,
                                Json.encodeToString(listOf(play.artists.trim()).filter(String::isNotBlank)),
                            ),
                        )
                        inserted
                    }
                dao.insert(HistoryProvenance(source, play.legacyId, play.songId, play.playedAt, play.remoteFeedbackToken, eventId))
                afterInsert?.invoke(index++)
            }
        }
    }
}

suspend fun MusicDatabase.recordHistoryPlay(
    song: SongItem,
    playedAt: Long,
    source: String = "LOCAL",
    token: String? = null,
    remoteSynced: Boolean = false,
    playTimeMs: Long? = null,
): Long? {
    if (song.id.isBlank()) return null
    return withDatabaseTransaction {
        val dao = dao()
        if (token != null && (dao.eventIdForToken(token) != null || dao.snapshotEventIdForToken(token) != null)) {
            return@withDatabaseTransaction null
        }
        dao.upsertHistorySong(song)
        val id =
            dao.insert(
                Event(
                    songId = song.id,
                    timestamp = playedAt.historyTimestamp(),
                    playTime = playTimeMs ?: 0,
                    playTimeKnown =
                        playTimeMs != null,
                    source = source,
                    remoteFeedbackToken = token,
                    remoteSynced = remoteSynced,
                ),
            )
        if (id > 0) {
            dao.insert(
                HistorySnapshot(
                    id,
                    song.title,
                    song.artists.joinToString(", ") {
                        it.name
                    },
                    song.album?.name,
                    song.duration,
                    song.thumbnail,
                    token,
                    Json.encodeToString(song.artists.map { it.name.trim() }),
                    song.album?.id?.takeIf(String::isNotBlank),
                ),
            )
        }
        id.takeIf { it > 0 }
    }
}

suspend fun MusicDatabase.history(): List<StoredHistoryRow> = dao().historyRows().map { it.toStoredHistoryRow() }

private fun HistoryRow.toStoredHistoryRow(): StoredHistoryRow {
    val row = this
    val event = row.event
    val hasSnapshot = row.snapshotEventId != null
    return StoredHistoryRow(
        id = event.id,
        songId = event.songId,
        title = row.snapshotTitle ?: row.title,
        artists = row.snapshotArtists ?: row.artists.orEmpty(),
        album = if (hasSnapshot) row.snapshotAlbum else row.album,
        duration = if (hasSnapshot) row.snapshotDuration else row.duration?.takeIf { it > 0 },
        thumbnailUrl = if (hasSnapshot) row.snapshotThumbnailUrl else row.thumbnailUrl,
        playedAt = event.timestamp.toInstant(TimeZone.UTC).toEpochMilliseconds(),
        source = event.source,
        remoteFeedbackToken = row.snapshotToken ?: event.remoteFeedbackToken,
        playTimeMs = event.playTime.takeIf { event.playTimeKnown },
        artistNames =
            if (hasSnapshot) {
                row.snapshotArtistNamesJson?.let { Json.decodeFromString<List<String>>(it) }
                    ?: listOfNotNull(row.snapshotArtists?.takeIf(String::isNotBlank))
            } else {
                null
            },
        albumId = if (hasSnapshot) row.snapshotAlbumId else row.catalogAlbumId,
    )
}

fun List<StoredHistoryRow>.visibleHistory(): List<StoredHistoryRow> {
    val blockedSongIds = BlockedContent.songIds()
    val names = BlockedContent.artists().map { it.name.trim() }.filter(String::isNotBlank)
    return filter { row ->
        row.songId !in blockedSongIds &&
            names.none { name ->
                (row.artistNames ?: listOf(row.artists)).any { it.trim().equals(name, ignoreCase = true) }
            }
    }
}

suspend fun MusicDatabase.recentVisibleHistory(
    limit: Int,
    sinceMs: Long? = null,
    untilMs: Long? = null,
): List<StoredHistoryRow> {
    require(limit >= 0)
    if (limit == 0) return emptyList()
    return useReaderConnection { connection ->
        connection.deferredTransaction {
            val result = mutableListOf<StoredHistoryRow>()
            var before: LocalDateTime? = null
            var beforeId = Long.MAX_VALUE
            val since = sinceMs?.takeUnless { it == Long.MIN_VALUE }?.historyTimestamp()
            val until = untilMs?.takeUnless { it == Long.MAX_VALUE }?.historyTimestamp()
            while (result.size < limit) {
                val pageSize = 256
                val page = dao().historyRowsPage(since, until, before, beforeId, pageSize)
                result += page.map { it.toStoredHistoryRow() }.visibleHistory().take(limit - result.size)
                if (page.size < pageSize) break
                before = page.last().event.timestamp
                beforeId = page.last().event.id
            }
            result
        }
    }
}
