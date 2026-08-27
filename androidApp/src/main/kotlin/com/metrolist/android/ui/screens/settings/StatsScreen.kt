package com.metrolist.android.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.R
import com.metrolist.android.data.HistoryAlbumStat
import com.metrolist.android.data.HistoryArtistStat
import com.metrolist.android.data.HistorySongStat
import com.metrolist.android.ui.components.YtGridItem
import com.metrolist.android.viewmodels.StatsPeriod
import com.metrolist.android.viewmodels.StatsViewModel
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.screens.StatisticsPeriod
import com.metrolist.shared.ui.screens.StatisticsScreenText
import com.metrolist.shared.ui.utils.artistArtworkShape
import org.koin.androidx.compose.koinViewModel

private enum class StatsDetail {
    TRACKS,
    ALBUMS,
    ARTISTS,
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StatsScreen(
    onNavigateBack: () -> Unit,
    onOpenDetail: (detail: String, period: String) -> Unit,
    viewModel: StatsViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val resources = LocalResources.current
    com.metrolist.shared.ui.screens.StatisticsScreen(
        text =
            StatisticsScreenText(
                title = stringResource(R.string.statistics),
                back = stringResource(R.string.back),
                refresh = stringResource(R.string.statistics_refresh),
                overview = stringResource(R.string.statistics_overview),
                detailed = stringResource(R.string.statistics_detailed),
                activity = stringResource(R.string.statistics_activity),
                listeningHabits = stringResource(R.string.statistics_listening_habits),
                tracks = stringResource(R.string.tracks),
                time = stringResource(R.string.statistics_time),
                artists = stringResource(R.string.artists),
                albums = stringResource(R.string.albums),
                noData = stringResource(R.string.statistics_no_data),
                periodLabels =
                    mapOf(
                        StatisticsPeriod.WEEK to resources.getQuantityString(R.plurals.n_week, 1, 1),
                        StatisticsPeriod.MONTH to resources.getQuantityString(R.plurals.n_month, 1, 1),
                        StatisticsPeriod.THREE_MONTHS to resources.getQuantityString(R.plurals.n_month, 3, 3),
                        StatisticsPeriod.SIX_MONTHS to resources.getQuantityString(R.plurals.n_month, 6, 6),
                        StatisticsPeriod.YEAR to resources.getQuantityString(R.plurals.n_year, 1, 1),
                        StatisticsPeriod.ALL to resources.getString(R.string.statistics_lifetime),
                    ),
                mondayShort = stringResource(R.string.statistics_weekday_monday_short),
                wednesdayShort = stringResource(R.string.statistics_weekday_wednesday_short),
                fridayShort = stringResource(R.string.statistics_weekday_friday_short),
                midnight = stringResource(R.string.statistics_hour_midnight),
                noon = stringResource(R.string.statistics_hour_noon),
                elevenPm = stringResource(R.string.statistics_hour_eleven_pm),
                formatDuration = { milliseconds ->
                    val hours = milliseconds / 3_600_000
                    val minutes = (milliseconds % 3_600_000) / 60_000
                    if (hours > 0) {
                        resources.getString(R.string.statistics_duration_hours_minutes, hours, minutes)
                    } else {
                        resources.getString(R.string.statistics_duration_minutes, minutes)
                    }
                },
                formatTrackCount = { count ->
                    resources.getQuantityString(R.plurals.statistics_tracks, count, count)
                },
                formatAlbumCount = { count ->
                    resources.getQuantityString(R.plurals.n_album, count, count)
                },
                formatArtistCount = { count ->
                    resources.getQuantityString(R.plurals.n_artist, count, count)
                },
                formatPeriodSummary = { period, tracks, duration ->
                    resources.getString(R.string.statistics_period_summary, period, tracks, duration)
                },
            ),
        state =
            com.metrolist.shared.ui.screens.StatisticsUiState(
                period = StatisticsPeriod.valueOf(uiState.period.name),
                totalTracks = uiState.totalScrobbles,
                totalTimeMs = uiState.totalTimeMs,
                artistCount = uiState.artistCount,
                albumCount = uiState.albumCount,
                dailyStats = uiState.dailyStats,
                hourlyStats = uiState.hourlyStats,
                tracks =
                    uiState.topSongs.mapIndexed { index, item ->
                        com.metrolist.shared.ui.screens.StatisticsItem(
                            id = "track:${item.songId}",
                            title = "${index + 1}. ${item.title}",
                            subtitle = playCountDuration(item.playCount, item.totalPlayTimeMs),
                            thumbnailUrl = item.thumbnailUrl,
                        )
                    },
                albums =
                    uiState.topAlbums.mapIndexed { index, item ->
                        com.metrolist.shared.ui.screens.StatisticsItem(
                            id = "album:$index:${item.name}",
                            title = "${index + 1}. ${item.name}",
                            subtitle = "${item.artists} · ${formatDuration(item.totalPlayTimeMs)}",
                            thumbnailUrl = item.thumbnailUrl,
                        )
                    },
                artists =
                    uiState.topArtists.mapIndexed { index, item ->
                        com.metrolist.shared.ui.screens.StatisticsItem(
                            id = "artist:$index:${item.name}",
                            title = "${index + 1}. ${item.name}",
                            subtitle = playCountDuration(item.playCount, item.totalPlayTimeMs),
                            thumbnailUrl = item.thumbnailUrl,
                            circularArtwork = true,
                        )
                    },
                isLoading = uiState.isLoading,
            ),
        onPeriodSelected = { period -> viewModel.setPeriod(StatsPeriod.valueOf(period.name)) },
        onRefresh = viewModel::refreshStats,
        onItemClick = { item ->
            val detail =
                when {
                    item.id.startsWith("track:") -> StatsDetail.TRACKS
                    item.id.startsWith("album:") -> StatsDetail.ALBUMS
                    else -> StatsDetail.ARTISTS
                }
            onOpenDetail(detail.name, uiState.period.name)
        },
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
    val statsDetail = remember(detail) { StatsDetail.entries.firstOrNull { it.name == detail } ?: StatsDetail.TRACKS }
    val miniPlayerInset = LocalMiniPlayerBottomInset.current

    LaunchedEffect(selectedPeriod) {
        if (uiState.period != selectedPeriod) {
            viewModel.setPeriod(selectedPeriod)
        }
    }

    DetailStatsContent(
        detail = statsDetail,
        songs = uiState.topSongs,
        albums = uiState.topAlbums,
        artists = uiState.topArtists,
        bottomInset = miniPlayerInset,
        onBack = onNavigateBack,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailStatsContent(
    detail: StatsDetail,
    songs: List<HistorySongStat>,
    albums: List<HistoryAlbumStat>,
    artists: List<HistoryArtistStat>,
    bottomInset: androidx.compose.ui.unit.Dp,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
    ) {
        TopAppBar(
            title = { Text(stringResource(detail.titleRes)) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                }
            },
        )
        DetailDrillDown(
            detail = detail,
            songs = songs,
            albums = albums,
            artists = artists,
            bottomInset = bottomInset,
        )
    }
}

@Composable
private fun DetailDrillDown(
    detail: StatsDetail,
    songs: List<HistorySongStat>,
    albums: List<HistoryAlbumStat>,
    artists: List<HistoryArtistStat>,
    bottomInset: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    val gridItems =
        when (detail) {
            StatsDetail.TRACKS -> {
                songs.mapIndexed { index, item ->
                    StatsGridItem(
                        item = item.toSongItem(index),
                        subtitle = playCountDuration(item.playCount, item.totalPlayTimeMs),
                        imageShape = RoundedCornerShape(12.dp),
                    )
                }
            }

            StatsDetail.ALBUMS -> {
                albums.mapIndexed { index, item ->
                    StatsGridItem(
                        item = item.toAlbumItem(index),
                        subtitle = "${item.artists} · ${formatDuration(item.totalPlayTimeMs)}",
                        imageShape = RoundedCornerShape(12.dp),
                    )
                }
            }

            StatsDetail.ARTISTS -> {
                artists.mapIndexed { index, item ->
                    StatsGridItem(
                        item = item.toArtistItem(index),
                        subtitle = playCountDuration(item.playCount, item.totalPlayTimeMs),
                        imageShape = artistArtworkShape(index, item.name),
                    )
                }
            }
        }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(140.dp),
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + bottomInset),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        itemsIndexed(gridItems, key = { index, item -> "${item.item.id}_${item.item.title}_$index" }) { _, gridItem ->
            YtGridItem(
                item = gridItem.item,
                onClick = null,
                modifier = Modifier.fillMaxWidth(),
                imageShape = gridItem.imageShape,
                subtitleOverride = gridItem.subtitle,
                fillWidth = true,
            )
        }
    }
}

private data class StatsGridItem(
    val item: YTItem,
    val subtitle: String,
    val imageShape: Shape,
)

@Composable
private fun HistorySongStat.toSongItem(index: Int): SongItem =
    SongItem(
        id = songId,
        title = "${index + 1}. $title",
        thumbnail = thumbnailUrl,
        artists = artists.toArtistTinyList(),
        album = null,
    )

@Composable
private fun HistoryAlbumStat.toAlbumItem(index: Int): AlbumItem =
    AlbumItem(
        id = "stats_album_${index}_$name",
        title = "${index + 1}. $name",
        thumbnail = thumbnailUrl,
        artists = artists.toArtistTinyList(),
    )

private fun HistoryArtistStat.toArtistItem(index: Int): ArtistItem =
    ArtistItem(
        id = "stats_artist_${index}_$name",
        title = "${index + 1}. $name",
        thumbnail = thumbnailUrl,
    )

@Composable
private fun String.toArtistTinyList(): List<ArtistTiny> =
    split(",")
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .ifEmpty { listOf(stringResource(R.string.unknown_artist)) }
        .map { ArtistTiny(id = null, name = it) }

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

private val StatsDetail.titleRes: Int
    get() =
        when (this) {
            StatsDetail.TRACKS -> R.string.statistics_top_tracks
            StatsDetail.ALBUMS -> R.string.statistics_top_albums
            StatsDetail.ARTISTS -> R.string.statistics_top_artists
        }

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
