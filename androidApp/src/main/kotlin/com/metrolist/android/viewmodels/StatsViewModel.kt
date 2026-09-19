package com.metrolist.android.viewmodels

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.android.data.HistoryAlbumStat
import com.metrolist.android.data.HistoryArtistStat
import com.metrolist.android.data.HistorySongStat
import com.metrolist.android.data.PlayHistoryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.ZonedDateTime
import com.metrolist.android.data.HistoryEntry as PlayHistoryEntry

enum class StatsPeriod {
    WEEK,
    MONTH,
    THREE_MONTHS,
    SIX_MONTHS,
    YEAR,
    ALL,
    ;

    @RequiresApi(Build.VERSION_CODES.O)
    fun getRange(): Pair<Long, Long> {
        val now = ZonedDateTime.now()
        return when (this) {
            WEEK -> now.minusWeeks(1).toInstant().toEpochMilli() to now.toInstant().toEpochMilli()
            MONTH -> now.minusMonths(1).toInstant().toEpochMilli() to now.toInstant().toEpochMilli()
            THREE_MONTHS -> now.minusMonths(3).toInstant().toEpochMilli() to now.toInstant().toEpochMilli()
            SIX_MONTHS -> now.minusMonths(6).toInstant().toEpochMilli() to now.toInstant().toEpochMilli()
            YEAR -> now.minusYears(1).toInstant().toEpochMilli() to now.toInstant().toEpochMilli()
            ALL -> 0L to now.toInstant().toEpochMilli()
        }
    }
}

data class StatsUiState(
    val period: StatsPeriod = StatsPeriod.WEEK,
    val topSongs: List<HistorySongStat> = emptyList(),
    val topArtists: List<HistoryArtistStat> = emptyList(),
    val topAlbums: List<HistoryAlbumStat> = emptyList(),
    val totalScrobbles: Int = 0,
    val totalTimeMs: Long = 0L,
    val dailyStats: Map<String, Int> = emptyMap(),
    val hourlyStats: Map<Int, Int> = emptyMap(),
    val recentScrobbles: List<PlayHistoryEntry> = emptyList(),
    val isLoading: Boolean = true,
    val artistCount: Int = 0,
    val albumCount: Int = 0,
)

class StatsViewModel(
    private val repository: PlayHistoryRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(StatsUiState())
    val uiState: StateFlow<StatsUiState> = _uiState.asStateFlow()

    init {
        loadStats(StatsPeriod.WEEK)
    }

    fun setPeriod(period: StatsPeriod) {
        _uiState.value = _uiState.value.copy(period = period)
        loadStats(period)
    }

    fun refreshStats() {
        loadStats(_uiState.value.period)
    }

    private fun loadStats(period: StatsPeriod) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val (sinceMs, untilMs) = period.getRange()

            val songs = repository.getMostPlayed(500, sinceMs, untilMs)
            val artists = repository.getArtistStats(500, sinceMs, untilMs)
            val albums = repository.getAlbumStats(500, sinceMs, untilMs)
            val allRecent = repository.getRecentHistorySince(sinceMs, untilMs, 10000)
            val daily = repository.getScrobblesPerDay(sinceMs, untilMs)
            val hourly = repository.getScrobblesPerHour(sinceMs, untilMs)
            val recent = repository.getRecentHistory(20)

            val songsWithArtists =
                songs.map { stat ->
                    val artistNames = repository.getArtistNamesForSong(stat.songId)
                    stat.copy(artists = artistNames)
                }

            _uiState.value =
                StatsUiState(
                    period = period,
                    topSongs = songsWithArtists,
                    topArtists = artists,
                    topAlbums = albums,
                    totalScrobbles = allRecent.size,
                    totalTimeMs = allRecent.sumOf { it.playTimeMs },
                    dailyStats = daily,
                    hourlyStats = hourly,
                    recentScrobbles = recent,
                    isLoading = false,
                    artistCount = artists.size,
                    albumCount = albums.size,
                )
        }
    }
}
