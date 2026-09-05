package com.metrolist.android.ui.screens.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.R
import com.metrolist.android.data.HistoryAlbumStat
import com.metrolist.android.data.HistoryArtistStat
import com.metrolist.android.data.HistorySongStat
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.viewmodels.StatsPeriod
import com.metrolist.android.viewmodels.StatsViewModel
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.screens.StatisticsDetail
import com.metrolist.shared.ui.screens.StatisticsDetailScreen
import com.metrolist.shared.ui.screens.StatisticsItem
import com.metrolist.shared.ui.screens.StatisticsPeriod
import com.metrolist.shared.ui.screens.StatisticsScreen
import com.metrolist.shared.ui.screens.StatisticsUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

@Composable
fun StatsScreen(
    onNavigateBack: () -> Unit,
    onOpenDetail: (detail: String, period: String) -> Unit,
    viewModel: StatsViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val playItem = rememberStatisticsPlaybackAction()
    StatisticsScreen(
        state =
            StatisticsUiState(
                period = StatisticsPeriod.valueOf(uiState.period.name),
                totalTracks = uiState.totalScrobbles,
                totalTimeMs = uiState.totalTimeMs,
                artistCount = uiState.artistCount,
                albumCount = uiState.albumCount,
                dailyStats = uiState.dailyStats,
                hourlyStats = uiState.hourlyStats,
                tracks = uiState.topSongs.mapIndexed { index, item -> item.toStatisticsItem(index) },
                albums = uiState.topAlbums.mapIndexed { index, item -> item.toStatisticsItem(index) },
                artists = uiState.topArtists.mapIndexed { index, item -> item.toStatisticsItem(index) },
                isLoading = uiState.isLoading,
            ),
        onPeriodSelected = { viewModel.setPeriod(StatsPeriod.valueOf(it.name)) },
        onRefresh = null,
        onItemClick = { item ->
            val detail =
                when {
                    item.id.startsWith("track:") -> StatisticsDetail.TRACKS
                    item.id.startsWith("album:") -> StatisticsDetail.ALBUMS
                    else -> StatisticsDetail.ARTISTS
                }
            onOpenDetail(detail.name, uiState.period.name)
        },
        onPlayItem = playItem,
        onNavigateBack = onNavigateBack,
    )
}

@Composable
fun StatsDetailScreen(
    detail: String,
    period: String,
    onNavigateBack: () -> Unit,
    viewModel: StatsViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val selectedPeriod = remember(period) { StatsPeriod.entries.firstOrNull { it.name == period } ?: StatsPeriod.WEEK }
    val selectedDetail = remember(detail) { StatisticsDetail.entries.firstOrNull { it.name == detail } ?: StatisticsDetail.TRACKS }
    val playItem = rememberStatisticsPlaybackAction()

    LaunchedEffect(selectedPeriod) {
        if (uiState.period != selectedPeriod) viewModel.setPeriod(selectedPeriod)
    }

    val items =
        when (selectedDetail) {
            StatisticsDetail.TRACKS -> uiState.topSongs.mapIndexed { index, item -> item.toStatisticsItem(index) }
            StatisticsDetail.ALBUMS -> uiState.topAlbums.mapIndexed { index, item -> item.toStatisticsItem(index) }
            StatisticsDetail.ARTISTS -> uiState.topArtists.mapIndexed { index, item -> item.toStatisticsItem(index) }
        }
    StatisticsDetailScreen(
        detail = selectedDetail,
        items = items,
        onNavigateBack = onNavigateBack,
        contentPadding = PaddingValues(bottom = LocalMiniPlayerBottomInset.current),
        onPlayItem = playItem,
    )
}

@Composable
private fun rememberStatisticsPlaybackAction(): (StatisticsItem) -> Unit {
    val playerConnection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()
    var playbackJob by remember { mutableStateOf<Job?>(null) }
    return { item ->
        if (item.id.startsWith("track:")) {
            playbackJob?.cancel()
            playbackJob =
                scope.launch {
                    GlobalYouTubeRepository.instance
                        .getSongMetadata(item.id.removePrefix("track:"))
                        ?.let { playerConnection?.playQueue(listOf(it), 0) }
                }
        }
    }
}

@Composable
private fun HistorySongStat.toStatisticsItem(index: Int) =
    StatisticsItem(
        id = "track:$songId",
        title = "${index + 1}. $title",
        subtitle = playCountDuration(playCount, totalPlayTimeMs),
        thumbnailUrl = thumbnailUrl,
    )

@Composable
private fun HistoryAlbumStat.toStatisticsItem(index: Int) =
    StatisticsItem(
        id = "album:$index:$name",
        title = "${index + 1}. $name",
        subtitle = "$artists · ${formatDuration(totalPlayTimeMs)}",
        thumbnailUrl = thumbnailUrl,
    )

@Composable
private fun HistoryArtistStat.toStatisticsItem(index: Int) =
    StatisticsItem(
        id = "artist:$index:$name",
        title = "${index + 1}. $name",
        subtitle = playCountDuration(playCount, totalPlayTimeMs),
        thumbnailUrl = thumbnailUrl,
        circularArtwork = true,
    )

@Composable
private fun playCountDuration(
    playCount: Int,
    timeMs: Long,
): String =
    stringResource(
        R.string.statistics_play_count_duration,
        pluralStringResource(R.plurals.n_time, playCount, playCount),
        formatDuration(timeMs),
    )

@Composable
private fun formatDuration(timeMs: Long): String {
    val totalSeconds = (timeMs / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "$hours:${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
    } else {
        "$minutes:${seconds.toString().padStart(2, '0')}"
    }
}
