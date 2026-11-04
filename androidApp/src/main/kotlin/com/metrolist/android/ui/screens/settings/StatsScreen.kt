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
import androidx.compose.ui.platform.LocalContext
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.data.HistoryAlbumStat
import com.metrolist.android.data.HistoryArtistStat
import com.metrolist.android.data.HistorySongStat
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.menu.SongMenu
import com.metrolist.android.utils.shareImage
import com.metrolist.android.viewmodels.StatsPeriod
import com.metrolist.android.viewmodels.StatsViewModel
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.n_time
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.generated.resources.statistics_load_failed
import com.metrolist.shared.generated.resources.statistics_play_count_duration
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.PopupContent
import com.metrolist.shared.ui.screens.StatisticsDetail
import com.metrolist.shared.ui.screens.StatisticsDetailScreen
import com.metrolist.shared.ui.screens.StatisticsItem
import com.metrolist.shared.ui.screens.StatisticsScreen
import com.metrolist.shared.ui.screens.StatisticsUiState
import com.metrolist.shared.ui.statistics.StatisticsDateRange
import com.metrolist.shared.utils.formatDuration
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel

@Composable
fun StatsScreen(
    onNavigateBack: () -> Unit,
    onOpenDetail: (detail: String, period: String, dateRange: StatisticsDateRange?) -> Unit,
    viewModel: StatsViewModel = koinViewModel(),
) {
    val context = LocalContext.current
    val shareLabel = stringResource(Res.string.share)
    val uiState by viewModel.uiState.collectAsState()
    val playItem = rememberStatisticsPlaybackAction()
    val openSongMenu = rememberStatisticsSongMenu(uiState.songItems)
    StatisticsScreen(
        exportLabel = shareLabel,
        onExport = { shareImage(context, it, shareLabel) },
        state =
            StatisticsUiState(
                period = uiState.period,
                dateRange = uiState.dateRange,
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
                hasLoaded = uiState.hasLoaded,
                errorMessage = if (uiState.loadFailed) stringResource(Res.string.statistics_load_failed) else null,
            ),
        onPeriodSelected = { viewModel.setPeriod(it) },
        onDateRangeSelected = { viewModel.setPeriod(uiState.period, it) },
        onRefresh = viewModel::refreshStats,
        onItemClick = { item ->
            val detail =
                when {
                    item.id.startsWith("track:") -> StatisticsDetail.TRACKS
                    item.id.startsWith("album:") -> StatisticsDetail.ALBUMS
                    else -> StatisticsDetail.ARTISTS
                }
            onOpenDetail(detail.name, uiState.period.name, uiState.dateRange)
        },
        onPlayItem = playItem,
        onSongMenu = openSongMenu,
        onNavigateBack = onNavigateBack,
        bottomContentPadding = LocalMiniPlayerBottomInset.current,
    )
}

@Composable
fun StatsDetailScreen(
    detail: String,
    period: String,
    dateRange: StatisticsDateRange?,
    onNavigateBack: () -> Unit,
    viewModel: StatsViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val selectedPeriod = remember(period) { StatsPeriod.entries.firstOrNull { it.name == period } ?: StatsPeriod.WEEK }
    val selectedDetail = remember(detail) { StatisticsDetail.entries.firstOrNull { it.name == detail } ?: StatisticsDetail.TRACKS }
    val playItem = rememberStatisticsPlaybackAction()
    val openSongMenu = rememberStatisticsSongMenu(uiState.songItems)

    LaunchedEffect(selectedPeriod, dateRange) {
        if (uiState.period != selectedPeriod || uiState.dateRange != dateRange) viewModel.setPeriod(selectedPeriod, dateRange)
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
        onSongMenu = openSongMenu,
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
        subtitle = "$artists ·\u00a0${formatDuration(totalPlayTimeMs)}",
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
        Res.string.statistics_play_count_duration,
        pluralStringResource(Res.plurals.n_time, playCount, playCount),
        formatDuration(timeMs),
    )

@Composable
private fun rememberStatisticsSongMenu(songs: Map<String, SongItem>): (StatisticsItem) -> Unit {
    var menuSong by remember { mutableStateOf<SongItem?>(null) }
    val player = LocalPlayerConnection.current
    PopupContent(menuSong) { song ->
        SongMenu(
            song = song,
            isLiked = SongLikeState.isLiked(song.id),
            onDismiss = { menuSong = null },
            onPlayNext = { player?.addToQueue(song, playNext = true) },
            onAddToQueue = { player?.addToQueue(song) },
            onLike = { SongLikeState.toggleLike(song) },
        )
    }
    return { item ->
        menuSong = songs[item.id.removePrefix("track:")]
    }
}
