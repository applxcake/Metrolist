package com.metrolist.android.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.android.data.HistoryAlbumStat
import com.metrolist.android.data.HistoryArtistStat
import com.metrolist.android.data.HistorySongStat
import com.metrolist.android.data.PlayHistoryRepository
import com.metrolist.shared.db.HistoryStatisticsSnapshot
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.screens.StatisticsPeriod
import com.metrolist.shared.ui.statistics.StatisticsDateRange
import com.metrolist.shared.ui.statistics.epochRange
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import com.metrolist.android.data.HistoryEntry as PlayHistoryEntry

typealias StatsPeriod = StatisticsPeriod

data class StatsUiState(
    val period: StatsPeriod = StatsPeriod.WEEK,
    val dateRange: StatisticsDateRange? = null,
    val topSongs: List<HistorySongStat> = emptyList(),
    val songItems: Map<String, SongItem> = emptyMap(),
    val topArtists: List<HistoryArtistStat> = emptyList(),
    val topAlbums: List<HistoryAlbumStat> = emptyList(),
    val totalScrobbles: Int = 0,
    val totalTimeMs: Long = 0L,
    val dailyStats: Map<String, Int> = emptyMap(),
    val hourlyStats: Map<Int, Int> = emptyMap(),
    val recentScrobbles: List<PlayHistoryEntry> = emptyList(),
    val isLoading: Boolean = true,
    val hasLoaded: Boolean = false,
    val loadFailed: Boolean = false,
    val artistCount: Int = 0,
    val albumCount: Int = 0,
)

class StatsViewModel internal constructor(
    private val loadSnapshot: suspend (Long, Long) -> HistoryStatisticsSnapshot,
    private val loadRecent: suspend () -> List<PlayHistoryEntry>,
) : ViewModel() {
    constructor(repository: PlayHistoryRepository) : this(repository::getStatisticsSnapshot, { repository.getRecentHistory(20) })

    private val _uiState = MutableStateFlow(StatsUiState())
    val uiState: StateFlow<StatsUiState> = _uiState.asStateFlow()

    private var statsJob: Job? = null

    init {
        loadStats(StatsPeriod.WEEK)
    }

    fun setPeriod(
        period: StatsPeriod,
        dateRange: StatisticsDateRange? = null,
    ) {
        _uiState.value = _uiState.value.copy(period = period, dateRange = dateRange, isLoading = true)
        loadStats(period, dateRange)
    }

    fun refreshStats() {
        loadStats(_uiState.value.period, _uiState.value.dateRange)
    }

    private fun loadStats(
        period: StatsPeriod,
        dateRange: StatisticsDateRange? = null,
    ) {
        statsJob?.cancel()
        statsJob =
            viewModelScope.launch {
                _uiState.value = _uiState.value.copy(isLoading = true, loadFailed = false)
                try {
                    val (sinceMs, untilMs) = period.epochRange(dateRange)

                    val snapshot = loadSnapshot(sinceMs, untilMs)
                    val songs =
                        snapshot.songs.take(500).map {
                            HistorySongStat(
                                it.songId,
                                it.title,
                                it.artists,
                                it.album,
                                it.thumbnailUrl,
                                it.playCount,
                                it.playTimeMs,
                                it.lastPlayedAt,
                            )
                        }
                    val artists = snapshot.artists.map { HistoryArtistStat(it.name, it.playCount, it.playTimeMs, it.thumbnailUrl) }
                    val albums = snapshot.albums.map { HistoryAlbumStat(it.name, it.artists, it.thumbnailUrl, it.playCount, it.playTimeMs) }
                    val totals = snapshot.totals
                    val daily = snapshot.daily.associate { it.bucket to it.playCount }
                    val hourly = snapshot.hourly.associate { it.bucket.toInt() to it.playCount }
                    val recent = loadRecent()

                    currentCoroutineContext().ensureActive()
                    _uiState.value =
                        StatsUiState(
                            period = period,
                            dateRange = dateRange,
                            topSongs = songs,
                            songItems = snapshot.songItems.associateBy { it.id },
                            topArtists = artists.take(500),
                            topAlbums = albums.take(500),
                            totalScrobbles = totals.playCount,
                            totalTimeMs = totals.playTimeMs,
                            dailyStats = daily,
                            hourlyStats = hourly,
                            recentScrobbles = recent,
                            isLoading = false,
                            hasLoaded = true,
                            artistCount = artists.size,
                            albumCount = albums.size,
                        )
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    _uiState.value = _uiState.value.copy(loadFailed = true)
                } finally {
                    if (currentCoroutineContext().isActive) _uiState.value = _uiState.value.copy(isLoading = false)
                }
            }
    }
}
