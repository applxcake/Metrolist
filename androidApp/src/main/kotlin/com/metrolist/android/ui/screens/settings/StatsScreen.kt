package com.metrolist.android.ui.screens.settings

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalIsTv
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.R
import com.metrolist.android.data.HistoryAlbumStat
import com.metrolist.android.data.HistoryArtistStat
import com.metrolist.android.data.HistorySongStat
import com.metrolist.android.ui.component.ChipsRow
import com.metrolist.android.ui.components.SquareImageStyleCarousel
import com.metrolist.android.ui.components.YtGridItem
import com.metrolist.android.ui.tv.tvFocusHighlight
import com.metrolist.android.ui.utils.artistArtworkShape
import com.metrolist.android.viewmodels.StatsPeriod
import com.metrolist.android.viewmodels.StatsUiState
import com.metrolist.android.viewmodels.StatsViewModel
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.screens.StatisticsPeriod
import com.metrolist.shared.ui.screens.StatisticsScreenText
import org.koin.androidx.compose.koinViewModel
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private enum class StatsTab {
    OVERVIEW,
    DETAILED,
}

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
                title = stringResource(R.string.statistics_title),
                back = stringResource(R.string.back),
                refresh = stringResource(R.string.statistics_refresh),
                overview = stringResource(R.string.statistics_overview),
                detailed = stringResource(R.string.statistics_detailed),
                activity = stringResource(R.string.statistics_activity),
                listeningHabits = stringResource(R.string.statistics_listening_habits),
                tracks = stringResource(R.string.statistics_tracks_label),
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MainStatsContent(
    uiState: StatsUiState,
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    onPeriodSelected: (StatsPeriod) -> Unit,
    onRefresh: () -> Unit,
    onOpenDetail: (StatsDetail) -> Unit,
    onBack: () -> Unit,
    pullRefreshState: PullToRefreshState,
    bottomInset: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    val isTv = LocalIsTv.current
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
    ) {
        TopAppBar(
            title = { Text(stringResource(R.string.statistics)) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                }
            },
            actions = {
                if (isTv) {
                    IconButton(onClick = onRefresh, modifier = Modifier.tvFocusHighlight(RoundedCornerShape(100.dp))) {
                        Icon(MetrolistIcons.Outlined.Refresh, contentDescription = stringResource(R.string.statistics_refresh))
                    }
                }
            },
        )

        PrimaryTabRow(selectedTabIndex = selectedTab) {
            StatsTab.entries.forEachIndexed { index, tab ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { onTabSelected(index) },
                    text = { Text(stringResource(tab.labelRes)) },
                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(12.dp)),
                )
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            PullToRefreshBox(
                isRefreshing = uiState.isLoading,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize(),
                state = pullRefreshState,
                indicator = {
                    PullToRefreshDefaults.LoadingIndicator(
                        state = pullRefreshState,
                        isRefreshing = uiState.isLoading,
                        modifier = Modifier.align(Alignment.TopCenter),
                    )
                },
            ) {
                if (selectedTab == StatsTab.OVERVIEW.ordinal) {
                    OverviewTab(
                        totalScrobbles = uiState.totalScrobbles,
                        artistCount = uiState.artistCount,
                        albumCount = uiState.albumCount,
                        totalTimeMs = uiState.totalTimeMs,
                        dailyStats = uiState.dailyStats,
                        hourlyStats = uiState.hourlyStats,
                        bottomInset = bottomInset,
                    )
                } else {
                    DetailedTab(
                        period = uiState.period,
                        totalScrobbles = uiState.totalScrobbles,
                        totalTimeMs = uiState.totalTimeMs,
                        topSongs = uiState.topSongs,
                        topAlbums = uiState.topAlbums,
                        topArtists = uiState.topArtists,
                        onPeriodSelected = onPeriodSelected,
                        onOpenDetail = onOpenDetail,
                        bottomInset = bottomInset,
                    )
                }
            }

            if (uiState.isLoading) {
                StatsLoadingOverlay()
            }
        }
    }
}

@Composable
private fun OverviewTab(
    totalScrobbles: Int,
    artistCount: Int,
    albumCount: Int,
    totalTimeMs: Long,
    dailyStats: Map<String, Int>,
    hourlyStats: Map<Int, Int>,
    bottomInset: androidx.compose.ui.unit.Dp,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + bottomInset),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            StatsCard(title = stringResource(R.string.statistics_overview)) {
                SummaryStatsGrid(totalScrobbles, artistCount, albumCount, totalTimeMs)
            }
        }
        item {
            StatsCard(title = stringResource(R.string.statistics_activity)) {
                ActivityHeatmap(dailyStats)
            }
        }
        item {
            StatsCard(title = stringResource(R.string.statistics_listening_habits)) {
                HourlyActivityChart(hourlyStats)
            }
        }
    }
}

@Composable
private fun DetailedTab(
    period: StatsPeriod,
    totalScrobbles: Int,
    totalTimeMs: Long,
    topSongs: List<HistorySongStat>,
    topAlbums: List<HistoryAlbumStat>,
    topArtists: List<HistoryArtistStat>,
    onPeriodSelected: (StatsPeriod) -> Unit,
    onOpenDetail: (StatsDetail) -> Unit,
    bottomInset: androidx.compose.ui.unit.Dp,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 16.dp + bottomInset),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            ChipsRow(
                chips = StatsPeriod.entries.map { statisticsPeriodLabel(it) },
                selectedIndex = StatsPeriod.entries.indexOf(period),
                onChipSelected = { index -> onPeriodSelected(StatsPeriod.entries[index]) },
            )
        }
        item {
            Text(
                text =
                    stringResource(
                        R.string.statistics_period_summary,
                        statisticsPeriodLabel(period),
                        pluralStringResource(R.plurals.statistics_tracks, totalScrobbles, totalScrobbles),
                        formatLongDuration(totalTimeMs),
                    ),
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        item {
            HorizontalStatsSection(
                title = pluralStringResource(R.plurals.statistics_tracks, totalScrobbles, totalScrobbles),
                onClick = { onOpenDetail(StatsDetail.TRACKS) },
            ) {
                TrackStatsCarousel(topSongs)
            }
        }
        item {
            HorizontalStatsSection(
                title = pluralStringResource(R.plurals.n_album, topAlbums.size, topAlbums.size),
                onClick = { onOpenDetail(StatsDetail.ALBUMS) },
            ) {
                AlbumStatsCarousel(topAlbums)
            }
        }
        item {
            HorizontalStatsSection(
                title = pluralStringResource(R.plurals.n_artist, topArtists.size, topArtists.size),
                onClick = { onOpenDetail(StatsDetail.ARTISTS) },
            ) {
                ArtistStatsCarousel(topArtists)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StatsLoadingOverlay() {
    val transition = rememberInfiniteTransition(label = "statsLoading")
    val shimmerOffset by transition.animateFloat(
        initialValue = -600f,
        targetValue = 1000f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 1400),
                repeatMode = RepeatMode.Restart,
            ),
        label = "statsLoadingShimmer",
    )
    val shimmerBrush =
        Brush.linearGradient(
            colors =
                listOf(
                    Color.Transparent,
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    Color.Transparent,
                ),
            start = Offset(shimmerOffset, 0f),
            end = Offset(shimmerOffset + 360f, 520f),
        )

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.14f))
                .background(shimmerBrush),
    )
}

@Composable
private fun StatsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            SectionHeader(title)
            content()
        }
    }
}

@Composable
private fun HorizontalStatsSection(
    title: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.primary,
            )
            Surface(
                onClick = onClick,
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(100.dp),
                color = Color.Transparent,
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Surface(
                        modifier = Modifier.size(34.dp, 26.dp),
                        shape = RoundedCornerShape(100.dp),
                        color = MaterialTheme.colorScheme.primary,
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                MetrolistIcons.Outlined.ChevronRight,
                                contentDescription = stringResource(R.string.statistics_view_all, title),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
private fun TrackStatsCarousel(items: List<HistorySongStat>) {
    val sectionItems = items.take(12)
    val subtitles = sectionItems.map { playCountDuration(it.playCount, it.totalPlayTimeMs) }
    SquareImageStyleCarousel(
        itemCount = sectionItems.size,
        title = { index -> "${index + 1}. ${sectionItems[index].title}" },
        subtitle = { index -> subtitles[index] },
        thumbnailUrl = { index -> sectionItems[index].thumbnailUrl },
        useMultiBrowseCarousel = false,
        enabled = false,
    )
}

@Composable
private fun AlbumStatsCarousel(items: List<HistoryAlbumStat>) {
    val sectionItems = items.take(12)
    SquareImageStyleCarousel(
        itemCount = sectionItems.size,
        title = { index -> "${index + 1}. ${sectionItems[index].name}" },
        subtitle = { index -> "${sectionItems[index].artists} · ${formatDuration(sectionItems[index].totalPlayTimeMs)}" },
        thumbnailUrl = { index -> sectionItems[index].thumbnailUrl },
        useMultiBrowseCarousel = false,
        enabled = false,
    )
}

@Composable
private fun ArtistStatsCarousel(items: List<HistoryArtistStat>) {
    val sectionItems = items.take(12)
    val subtitles = sectionItems.map { playCountDuration(it.playCount, it.totalPlayTimeMs) }
    SquareImageStyleCarousel(
        itemCount = sectionItems.size,
        title = { index -> "${index + 1}. ${sectionItems[index].name}" },
        subtitle = { index -> subtitles[index] },
        thumbnailUrl = { index -> sectionItems[index].thumbnailUrl },
        imageShape = { index -> artistArtworkShape(index, sectionItems[index].name) },
        useMultiBrowseCarousel = false,
        enabled = false,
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
        .ifEmpty { listOf(stringResource(R.string.widget_recognizer_unknown_artist)) }
        .map { ArtistTiny(id = null, name = it) }

@Composable
private fun SectionHeader(title: String) {
    Text(
        title,
        modifier = Modifier.padding(bottom = 10.dp),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun SummaryStatsGrid(
    totalScrobbles: Int,
    artistCount: Int,
    albumCount: Int,
    totalTimeMs: Long,
) {
    val tracksLabel = stringResource(R.string.statistics_tracks_label)
    val timeLabel = stringResource(R.string.statistics_time)
    val artistsLabel = stringResource(R.string.artists)
    val albumsLabel = stringResource(R.string.albums)
    val duration = formatLongDuration(totalTimeMs)
    val useSingleColumn = LocalConfiguration.current.fontScale >= 1.3f
    BoxWithConstraints {
        if (useSingleColumn || maxWidth < 320.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard(tracksLabel, totalScrobbles.toString(), Modifier.fillMaxWidth())
                StatCard(timeLabel, duration, Modifier.fillMaxWidth())
                StatCard(artistsLabel, artistCount.toString(), Modifier.fillMaxWidth())
                StatCard(albumsLabel, albumCount.toString(), Modifier.fillMaxWidth())
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(tracksLabel, totalScrobbles.toString(), Modifier.weight(1f))
                    StatCard(timeLabel, duration, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(artistsLabel, artistCount.toString(), Modifier.weight(1f))
                    StatCard(albumsLabel, albumCount.toString(), Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ActivityHeatmap(dailyStats: Map<String, Int>) {
    val maxScrobbles = dailyStats.values.maxOrNull() ?: 1
    val today = LocalDate.now()
    val startDate = today.minusWeeks(14).with(java.time.DayOfWeek.MONDAY)
    val weekdayFormatter = remember { DateTimeFormatter.ofPattern("EEE", Locale.getDefault()) }
    val weekdayLabels =
        remember(startDate) {
            List(7) { day -> if (day % 2 == 0) startDate.plusDays(day.toLong()).format(weekdayFormatter) else "" }
        }
    val totalTracks = dailyStats.values.sum()
    val chartDescription = "${stringResource(
        R.string.statistics_activity,
    )}: ${pluralStringResource(R.plurals.statistics_tracks, totalTracks, totalTracks)}"

    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = chartDescription },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            weekdayLabels.forEach { label ->
                Box(Modifier.size(width = 28.dp, height = 13.dp), contentAlignment = Alignment.CenterStart) {
                    if (label.isNotEmpty()) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween) {
            for (w in 0 until 15) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (d in 0 until 7) {
                        val date = startDate.plusWeeks(w.toLong()).plusDays(d.toLong())
                        val dateStr = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
                        val count = dailyStats[dateStr] ?: 0
                        val color =
                            if (count == 0) {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            } else {
                                lerp(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                                    MaterialTheme.colorScheme.primary,
                                    (count.toFloat() / maxScrobbles).coerceIn(0f, 1f),
                                )
                            }
                        Box(
                            modifier = Modifier.size(13.dp).clip(RoundedCornerShape(3.dp)).background(color),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HourlyActivityChart(hourlyStats: Map<Int, Int>) {
    val maxCount = hourlyStats.values.maxOrNull() ?: 1
    var selectedHour by remember(hourlyStats) { mutableIntStateOf(hourlyStats.maxByOrNull { it.value }?.key ?: 0) }
    val selectedCount = hourlyStats[selectedHour] ?: 0
    val guideValues = listOf(maxCount, (maxCount / 2).coerceAtLeast(1), 0)
    val totalTracks = hourlyStats.values.sum()
    val chartDescription = "${stringResource(
        R.string.statistics_listening_habits,
    )}: ${pluralStringResource(R.plurals.statistics_tracks, totalTracks, totalTracks)}"
    val selectedDescription =
        stringResource(
            R.string.statistics_hour_track_count,
            formatHourRange(selectedHour),
            pluralStringResource(R.plurals.statistics_tracks, selectedCount, selectedCount),
        )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            shape = RoundedCornerShape(100.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Text(
                text =
                    stringResource(
                        R.string.statistics_hour_track_count,
                        formatHourRange(selectedHour),
                        pluralStringResource(R.plurals.statistics_tracks, selectedCount, selectedCount),
                    ),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
            )
        }
        Row(
            Modifier.fillMaxWidth().height(128.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxHeight().width(34.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                guideValues.forEach { value ->
                    Text(
                        "$value",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics(mergeDescendants = true) {
                            contentDescription = chartDescription
                            stateDescription = selectedDescription
                        }.focusable()
                        .tvFocusHighlight(RoundedCornerShape(8.dp))
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            selectedHour =
                                when (event.key) {
                                    Key.DirectionLeft -> (selectedHour - 1).coerceAtLeast(0)
                                    Key.DirectionRight -> (selectedHour + 1).coerceAtMost(23)
                                    else -> return@onPreviewKeyEvent false
                                }
                            true
                        }.pointerInput(hourlyStats) {
                            fun updateSelectedHour(x: Float) {
                                selectedHour = ((x / size.width) * 24f).toInt().coerceIn(0, 23)
                            }

                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    event.changes.firstOrNull()?.position?.let { position ->
                                        if (position.x in 0f..size.width.toFloat()) {
                                            updateSelectedHour(position.x)
                                        }
                                    }
                                }
                            }
                        }.pointerInput(hourlyStats) {
                            detectTapGestures { offset ->
                                selectedHour = ((offset.x / size.width) * 24f).toInt().coerceIn(0, 23)
                            }
                        },
            ) {
                val lineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                Canvas(Modifier.fillMaxSize()) {
                    val lineYs = listOf(0f, size.height / 2f, size.height)
                    lineYs.forEach { y ->
                        drawLine(lineColor, start = Offset(0f, y), end = Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    }
                }
                Row(
                    Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    for (h in 0..23) {
                        val count = hourlyStats[h] ?: 0
                        val heightFactor = count.toFloat() / maxCount
                        val isSelected = h == selectedHour
                        Box(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight(if (count == 0) 0.04f else heightFactor.coerceIn(0.08f, 1f))
                                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                    .background(
                                        when {
                                            isSelected -> MaterialTheme.colorScheme.primary
                                            count > 0 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.64f)
                                            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                        },
                                    ),
                        )
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 42.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(0, 6, 12, 18, 23).forEach { hour ->
                Text(formatHour(hour), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun formatHourRange(hour: Int): String = "${formatHour(hour)}-${formatHour((hour + 1) % 24)}"

private fun formatHour(hour: Int): String = LocalTime.of(hour, 0).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))

@Composable
private fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
        }
    }
}

private fun lerp(
    start: Color,
    stop: Color,
    fraction: Float,
): Color =
    Color(
        red = start.red + (stop.red - start.red) * fraction,
        green = start.green + (stop.green - start.green) * fraction,
        blue = start.blue + (stop.blue - start.blue) * fraction,
        alpha = start.alpha + (stop.alpha - start.alpha) * fraction,
    )

@Composable
private fun formatLongDuration(timeMs: Long): String {
    val hours = timeMs / 3_600_000
    val minutes = (timeMs % 3_600_000) / 60_000
    return if (hours > 0) {
        stringResource(R.string.statistics_duration_hours_minutes, hours, minutes)
    } else {
        stringResource(R.string.statistics_duration_minutes, minutes)
    }
}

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

private val StatsTab.labelRes: Int
    get() =
        when (this) {
            StatsTab.OVERVIEW -> R.string.statistics_overview
            StatsTab.DETAILED -> R.string.statistics_detailed
        }

private val StatsDetail.titleRes: Int
    get() =
        when (this) {
            StatsDetail.TRACKS -> R.string.statistics_top_tracks
            StatsDetail.ALBUMS -> R.string.statistics_top_albums
            StatsDetail.ARTISTS -> R.string.statistics_top_artists
        }

@Composable
private fun statisticsPeriodLabel(period: StatsPeriod): String =
    when (period) {
        StatsPeriod.WEEK -> pluralStringResource(R.plurals.n_week, 1, 1)
        StatsPeriod.MONTH -> pluralStringResource(R.plurals.n_month, 1, 1)
        StatsPeriod.THREE_MONTHS -> pluralStringResource(R.plurals.n_month, 3, 3)
        StatsPeriod.SIX_MONTHS -> pluralStringResource(R.plurals.n_month, 6, 6)
        StatsPeriod.YEAR -> pluralStringResource(R.plurals.n_year, 1, 1)
        StatsPeriod.ALL -> stringResource(R.string.statistics_lifetime)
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
