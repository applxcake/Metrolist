package com.metrolist.shared.db

import androidx.room.RoomRawQuery
import com.metrolist.shared.api.YouTubeHistoryEntry
import com.metrolist.shared.db.daos.HistoryRow
import com.metrolist.shared.db.entities.Event
import com.metrolist.shared.db.entities.HistoryProvenance
import com.metrolist.shared.db.entities.HistorySnapshot
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.state.GlobalInnerTube
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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

data class HistorySyncRow(
    val id: Long,
    val songId: String,
    val playedAt: Long,
    val source: String,
    val remoteFeedbackToken: String?,
    val playTimeMs: Long?,
    val remoteSynced: Boolean,
)

internal class HistorySyncIndex(
    rows: List<HistorySyncRow>,
) {
    private val tokens = mutableMapOf<String, HistorySyncRow>()
    private val days = mutableMapOf<Pair<String, Long>, Int>()

    init {
        rows.forEach(::add)
    }

    fun find(token: String?): HistorySyncRow? = token?.takeIf(String::isNotBlank)?.let(tokens::get)

    fun containsDay(
        songId: String,
        playedAt: Long,
    ): Boolean = (songId to playedAt / HISTORY_DAY_MS) in days

    fun add(row: HistorySyncRow) {
        row.remoteFeedbackToken?.takeIf(String::isNotBlank)?.let { token ->
            val previous = tokens[token]
            if (previous == null || (previous.playTimeMs != null && row.playTimeMs == null) || previous.id == row.id) tokens[token] = row
        }
        if (row.source == "YOUTUBE") {
            val key = row.songId to row.playedAt / HISTORY_DAY_MS
            days[key] = (days[key] ?: 0) + 1
        }
    }

    fun update(
        row: HistorySyncRow,
        playedAt: Long,
    ) {
        if (row.source == "YOUTUBE") {
            val key = row.songId to row.playedAt / HISTORY_DAY_MS
            val count = days.getValue(key) - 1
            if (count == 0) days.remove(key) else days[key] = count
        }
        add(row.copy(playedAt = playedAt, source = "YOUTUBE", remoteSynced = true))
    }
}

internal suspend fun MusicDatabase.historySyncIndex(entries: List<Pair<YouTubeHistoryEntry, Long?>>): HistorySyncIndex {
    val rows = mutableMapOf<Long, HistorySyncRow>()

    suspend fun read(
        where: String,
        args: List<Any>,
    ) {
        val query =
            RoomRawQuery(
                "SELECT e.id, e.songId, e.timestamp AS playedAt, e.source, e.remoteSynced, " +
                    "COALESCE(h.remoteFeedbackToken, e.remoteFeedbackToken) AS remoteFeedbackToken, " +
                    "CASE WHEN e.playTimeKnown THEN e.playTime ELSE NULL END AS playTimeMs " +
                    "FROM event e LEFT JOIN history_snapshot h ON h.eventId = e.id WHERE $where ORDER BY e.timestamp DESC, e.id DESC",
            ) { statement ->
                args.forEachIndexed { index, value ->
                    when (value) {
                        is String -> statement.bindText(index + 1, value)
                        is Long -> statement.bindLong(index + 1, value)
                    }
                }
            }
        dao().historySyncRows(query).forEach { rows[it.id] = it }
    }
    entries.mapNotNull { it.first.feedbackToken }.distinct().chunked(400).forEach { tokens ->
        val placeholders = tokens.joinToString { "?" }
        read(
            "e.id IN (SELECT id FROM event WHERE remoteFeedbackToken IN ($placeholders) UNION SELECT eventId FROM history_snapshot WHERE remoteFeedbackToken IN ($placeholders))",
            tokens + tokens,
        )
    }
    entries.filter { it.second != null && it.second!! > 0 }.groupBy { it.second!! / HISTORY_DAY_MS }.forEach { (day, matches) ->
        matches.map { it.first.song.id }.distinct().chunked(500).forEach { ids ->
            read(
                "e.source = 'YOUTUBE' AND e.timestamp >= ? AND e.timestamp < ? AND e.songId IN (${ids.joinToString { "?" }})",
                listOf(day * HISTORY_DAY_MS, (day + 1) * HISTORY_DAY_MS) + ids,
            )
        }
    }
    return HistorySyncIndex(rows.values.sortedWith(compareByDescending<HistorySyncRow> { it.playedAt }.thenByDescending { it.id }))
}

suspend fun MusicDatabase.syncYouTubeHistory(estimate: (String, Int, String) -> Long?): Boolean =
    historySyncMutex.withLock {
        val repository = GlobalYouTubeRepository.instance
        if (!repository.isHistorySyncEnabled()) return@withLock false
        val now = Clock.System.now().toEpochMilliseconds()
        if (now - lastHistorySyncMs < 5 * 60_000L) return@withLock false
        val contentLanguage = GlobalInnerTube.instance.locale.hl
        val result = repository.getHistoryResult()
        val entries = result.entries.mapIndexed { index, entry -> entry to estimate(entry.playedText, index, contentLanguage) }
        val known = historySyncIndex(entries)
        var changed = false
        entries.forEach { (entry, playedAt) ->
            if (applyYouTubeHistoryEntry(entry, playedAt, known)) changed = true
        }
        if (result.complete) lastHistorySyncMs = Clock.System.now().toEpochMilliseconds()
        changed
    }

internal suspend fun MusicDatabase.applyYouTubeHistoryEntry(
    entry: YouTubeHistoryEntry,
    playedAt: Long?,
    known: HistorySyncIndex? = null,
): Boolean {
    if (entry.song.id.isBlank() || playedAt == null || playedAt <= 0L) return false
    val rows = known ?: historySyncIndex(listOf(entry to playedAt))
    val existing = rows.find(entry.feedbackToken)
    if (existing != null && entry.playedText.isNotBlank()) {
        if (existing.playedAt == playedAt && existing.source == "YOUTUBE" && existing.remoteSynced) return false
        dao().updateHistoryTimestamp(existing.id, playedAt.historyTimestamp())
        rows.update(existing, playedAt)
        return true
    }
    if (existing != null || (entry.feedbackToken.isNullOrBlank() && rows.containsDay(entry.song.id, playedAt))) return false
    val id =
        recordHistoryPlay(entry.song, playedAt, "YOUTUBE", entry.feedbackToken?.takeIf(String::isNotBlank), remoteSynced = true)
            ?: return false
    rows.add(HistorySyncRow(id, entry.song.id, playedAt, "YOUTUBE", entry.feedbackToken, null, true))
    return true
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
            if (source == "LOCAL" && playTimeMs != null && playTimeMs > 0) {
                dao.incrementTotalPlayTime(song.id, playTimeMs)
            }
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

internal fun HistoryRow.toStoredHistoryRow(): StoredHistoryRow {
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

data class HistoryCursor(
    val playedAt: Long,
    val id: Long,
)

suspend fun MusicDatabase.recentVisibleHistory(
    limit: Int,
    sinceMs: Long? = null,
    untilMs: Long? = null,
    before: HistoryCursor? = null,
    catalogArtistIds: Boolean = false,
): List<StoredHistoryRow> = visibleHistoryRows(limit, sinceMs, untilMs, before, catalogArtistIds)

suspend fun MusicDatabase.deleteHistoryEntries(
    ids: Set<Long>,
    removeRemote: (suspend (List<String>) -> Unit)? = null,
) {
    if (ids.isEmpty()) return
    val chunks = ids.toList().chunked(500)
    if (removeRemote != null) {
        val tokens =
            chunks
                .flatMap { dao().historyTokens(it) }
                .filter(String::isNotBlank)
                .distinct()
        removeRemote(tokens)
    }
    withDatabaseTransaction {
        chunks.forEach { dao().deleteHistoryIds(it) }
    }
}
