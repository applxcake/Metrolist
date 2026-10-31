@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.constants.GridRowSpacing
import com.metrolist.shared.constants.GridTileSpacing
import com.metrolist.shared.constants.currentGridCells
import com.metrolist.shared.constants.currentGridThumbnailHeight
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.albums
import com.metrolist.shared.generated.resources.artists
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.n_album
import com.metrolist.shared.generated.resources.n_artist
import com.metrolist.shared.generated.resources.n_month
import com.metrolist.shared.generated.resources.n_week
import com.metrolist.shared.generated.resources.n_year
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.refreshing
import com.metrolist.shared.generated.resources.statistics
import com.metrolist.shared.generated.resources.statistics_activity
import com.metrolist.shared.generated.resources.statistics_detailed
import com.metrolist.shared.generated.resources.statistics_duration_hours_minutes
import com.metrolist.shared.generated.resources.statistics_duration_minutes
import com.metrolist.shared.generated.resources.statistics_lifetime
import com.metrolist.shared.generated.resources.statistics_listening_habits
import com.metrolist.shared.generated.resources.statistics_no_data
import com.metrolist.shared.generated.resources.statistics_overview
import com.metrolist.shared.generated.resources.statistics_period_summary
import com.metrolist.shared.generated.resources.statistics_plays
import com.metrolist.shared.generated.resources.statistics_plays_label
import com.metrolist.shared.generated.resources.statistics_refresh
import com.metrolist.shared.generated.resources.statistics_share
import com.metrolist.shared.generated.resources.statistics_time
import com.metrolist.shared.generated.resources.statistics_top_albums
import com.metrolist.shared.generated.resources.statistics_top_artists
import com.metrolist.shared.generated.resources.statistics_top_tracks
import com.metrolist.shared.generated.resources.tracks
import com.metrolist.shared.ui.components.ChipShelf
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.components.SegmentedToggle
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.onSecondaryClick
import com.metrolist.shared.ui.statistics.ActivityHeatmap
import com.metrolist.shared.ui.statistics.HourlyActivityChart
import com.metrolist.shared.ui.statistics.StatisticsDateRange
import com.metrolist.shared.ui.statistics.StatisticsDateRangePicker
import com.metrolist.shared.ui.statistics.StatisticsShareDialog
import com.metrolist.shared.ui.statistics.canExportStatistics
import com.metrolist.shared.ui.statistics.statisticsDateRangeLabel
import com.metrolist.shared.ui.theme.uiEnhanced
import com.metrolist.shared.ui.utils.DragScrollableColumn
import com.metrolist.shared.ui.utils.DragScrollableGrid
import com.metrolist.shared.ui.utils.artistArtworkShape
import com.metrolist.shared.ui.utils.carouselScroll
import com.metrolist.shared.ui.utils.desktopArrowScroll
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

enum class StatisticsPeriod {
    WEEK,
    MONTH,
    THREE_MONTHS,
    SIX_MONTHS,
    YEAR,
    ALL,
}

enum class StatisticsDetail {
    TRACKS,
    ALBUMS,
    ARTISTS,
}

data class StatisticsItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String?,
    val circularArtwork: Boolean = false,
    val isClickable: Boolean = true,
)

data class StatisticsUiState(
    val period: StatisticsPeriod = StatisticsPeriod.WEEK,
    val dateRange: StatisticsDateRange? = null,
    val totalTracks: Int = 0,
    val totalTimeMs: Long = 0L,
    val artistCount: Int = 0,
    val albumCount: Int = 0,
    val dailyStats: Map<String, Int> = emptyMap(),
    val hourlyStats: Map<Int, Int> = emptyMap(),
    val tracks: List<StatisticsItem> = emptyList(),
    val albums: List<StatisticsItem> = emptyList(),
    val artists: List<StatisticsItem> = emptyList(),
    val isLoading: Boolean = false,
    val hasLoaded: Boolean = !isLoading,
    val errorMessage: String? = null,
)

@Composable
fun StatisticsScreen(
    state: StatisticsUiState,
    onPeriodSelected: (StatisticsPeriod) -> Unit,
    onDateRangeSelected: (StatisticsDateRange) -> Unit,
    onRefresh: (() -> Unit)?,
    exportLabel: String,
    onExport: suspend (ImageBitmap) -> Boolean,
    onItemClick: (StatisticsItem) -> Unit = {},
    onPlayItem: ((StatisticsItem) -> Unit)? = null,
    onSongMenu: ((StatisticsItem) -> Unit)? = null,
    onNavigateBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    showHeader: Boolean = true,
    bottomContentPadding: Dp = 0.dp,
    onArtistVisible: (suspend (StatisticsItem) -> Unit)? = null,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val isRefreshing = state.isLoading && state.hasLoaded
    val contentAlpha by animateFloatAsState(
        targetValue = if (isRefreshing) 0.7f else 1f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
    )
    var shareSnapshot by remember { mutableStateOf<StatisticsUiState?>(null) }
    shareSnapshot?.let { snapshot ->
        val snapshotPeriod = snapshot.dateRange?.let { statisticsDateRangeLabel(it) } ?: periodLabel(snapshot.period)
        StatisticsShareDialog(
            state = snapshot,
            period = snapshotPeriod,
            summary =
                stringResource(
                    Res.string.statistics_period_summary,
                    snapshotPeriod,
                    playCount(snapshot.totalTracks),
                    statisticsDuration(snapshot.totalTimeMs),
                ),
            exportLabel = exportLabel,
            onExport = onExport,
            onDismiss = { shareSnapshot = null },
        )
    }

    Surface(modifier = modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            if (showHeader || onRefresh != null || state.canExportStatistics()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showHeader && onNavigateBack != null) {
                        IconButton(onClick = onNavigateBack, shapes = IconButtonDefaults.shapes()) {
                            Icon(
                                MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(Res.string.back),
                            )
                        }
                    }
                    if (showHeader) {
                        Text(
                            stringResource(Res.string.statistics),
                            modifier = Modifier.weight(1f).semantics { heading() },
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    IconButton(
                        onClick = { shareSnapshot = state },
                        enabled = state.canExportStatistics(),
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(MetrolistIcons.Outlined.Share, contentDescription = stringResource(Res.string.statistics_share))
                    }
                    if (onRefresh != null) {
                        IconButton(onClick = onRefresh, enabled = !state.isLoading, shapes = IconButtonDefaults.shapes()) {
                            Icon(
                                MetrolistIcons.Outlined.Refresh,
                                contentDescription = stringResource(Res.string.statistics_refresh),
                            )
                        }
                    }
                }
            }

            state.errorMessage?.let { message ->
                Text(message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
            }
            // Reserve the indicator's space so refreshing never moves the content or scroll position.
            Box(Modifier.fillMaxWidth().height(10.dp)) {
                if (isRefreshing) {
                    val refreshing = stringResource(Res.string.refreshing)
                    LinearWavyProgressIndicator(
                        modifier =
                            Modifier.fillMaxWidth().semantics {
                                contentDescription = refreshing
                                liveRegion = LiveRegionMode.Polite
                            },
                    )
                }
            }
            PeriodChips(state.period.takeIf { state.dateRange == null }, onPeriodSelected)
            StatisticsDateRangePicker(state.dateRange, onDateRangeSelected)
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val useSplitLayout = maxWidth >= 900.dp
                if (state.isLoading && !state.hasLoaded) {
                    LoadingScreen(Modifier.background(MaterialTheme.colorScheme.surface))
                } else if (useSplitLayout) {
                    Row(Modifier.fillMaxSize().graphicsLayer { alpha = contentAlpha }) {
                        OverviewPane(state, Modifier.weight(1f).fillMaxHeight(), bottomContentPadding)
                        VerticalDivider(Modifier.fillMaxHeight().padding(vertical = 16.dp))
                        DetailedPane(
                            state = state,
                            onItemClick = onItemClick,
                            onPlayItem = onPlayItem,
                            onSongMenu = onSongMenu,
                            onArtistVisible = onArtistVisible,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            bottomContentPadding = bottomContentPadding,
                        )
                    }
                } else {
                    Column(Modifier.fillMaxSize().graphicsLayer { alpha = contentAlpha }) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            SegmentedToggle(
                                selectedIndex = selectedTab,
                                labels =
                                    listOf(
                                        stringResource(Res.string.statistics_overview),
                                        stringResource(Res.string.statistics_detailed),
                                    ),
                                onSelected = { selectedTab = it },
                            )
                        }
                        if (selectedTab == 0) {
                            OverviewPane(state, Modifier.weight(1f), bottomContentPadding)
                        } else {
                            DetailedPane(
                                state = state,
                                onItemClick = onItemClick,
                                onPlayItem = onPlayItem,
                                onSongMenu = onSongMenu,
                                onArtistVisible = onArtistVisible,
                                modifier = Modifier.weight(1f),
                                bottomContentPadding = bottomContentPadding,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewPane(
    state: StatisticsUiState,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 0.dp,
) {
    val listState = rememberLazyListState()
    DragScrollableColumn(
        state = listState,
        modifier = modifier.desktopArrowScroll(listState),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            StatisticsCard(stringResource(Res.string.statistics_overview)) {
                SummaryGrid(state)
            }
        }
        item {
            StatisticsCard(stringResource(Res.string.statistics_activity)) {
                ActivityHeatmap(state.dailyStats, state.period, state.dateRange)
            }
        }
        item {
            StatisticsCard(stringResource(Res.string.statistics_listening_habits)) {
                HourlyActivityChart(state.hourlyStats)
            }
        }
    }
}

@Composable
private fun DetailedPane(
    state: StatisticsUiState,
    onItemClick: (StatisticsItem) -> Unit,
    onPlayItem: ((StatisticsItem) -> Unit)? = null,
    onSongMenu: ((StatisticsItem) -> Unit)? = null,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 0.dp,
    onArtistVisible: (suspend (StatisticsItem) -> Unit)? = null,
) {
    val listState = rememberLazyListState()
    DragScrollableColumn(
        state = listState,
        modifier = modifier.desktopArrowScroll(listState),
        contentPadding = PaddingValues(start = 0.dp, top = 12.dp, end = 0.dp, bottom = 12.dp + bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Text(
                stringResource(
                    Res.string.statistics_period_summary,
                    state.dateRange?.let { statisticsDateRangeLabel(it) } ?: periodLabel(state.period),
                    playCount(state.totalTracks),
                    statisticsDuration(state.totalTimeMs),
                ),
                modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Medium,
            )
        }
        item {
            StatisticsCarousel(playCount(state.totalTracks), state.tracks, onItemClick, onPlayItem, onSongMenu)
        }
        item {
            StatisticsCarousel(albumCount(state.albumCount), state.albums, onItemClick, onPlayItem)
        }
        item {
            StatisticsCarousel(artistCount(state.artistCount), state.artists, onItemClick, onPlayItem, onItemVisible = onArtistVisible)
        }
    }
}

@Composable
private fun PeriodChips(
    selected: StatisticsPeriod?,
    onSelected: (StatisticsPeriod) -> Unit,
) {
    ChipShelf(
        options = StatisticsPeriod.entries,
        selectedOption = selected,
        onSelectionChange = { it?.let(onSelected) },
        label = { periodLabel(it) },
        selectionRequired = true,
    )
}

@Composable
private fun StatisticsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                title,
                modifier = Modifier.padding(bottom = 10.dp).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            content()
        }
    }
}

@Composable
private fun SummaryGrid(state: StatisticsUiState) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(state.totalTracks, state.totalTimeMs, state.artistCount, state.albumCount) {
        anim.snapTo(0f)
        anim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 850, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)),
        )
    }
    val progress = anim.value

    val animatedTracks = (state.totalTracks * progress).roundToInt()
    val animatedTimeMs = (state.totalTimeMs * progress).toLong()
    val animatedArtists = (state.artistCount * progress).roundToInt()
    val animatedAlbums = (state.albumCount * progress).roundToInt()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryCard(stringResource(Res.string.statistics_plays_label), animatedTracks.toString(), Modifier.weight(1f))
            SummaryCard(stringResource(Res.string.statistics_time), statisticsDuration(animatedTimeMs), Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryCard(stringResource(Res.string.artists), animatedArtists.toString(), Modifier.weight(1f))
            SummaryCard(stringResource(Res.string.albums), animatedAlbums.toString(), Modifier.weight(1f))
        }
    }
}

@Composable
private fun SummaryCard(
    label: String,
    value: String,
    modifier: Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
fun StatisticsDetailScreen(
    detail: StatisticsDetail,
    items: List<StatisticsItem>,
    onNavigateBack: () -> Unit,
    onItemClick: ((StatisticsItem) -> Unit)? = null,
    onPlayItem: ((StatisticsItem) -> Unit)? = null,
    onSongMenu: ((StatisticsItem) -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(
                            when (detail) {
                                StatisticsDetail.TRACKS -> Res.string.statistics_top_tracks
                                StatisticsDetail.ALBUMS -> Res.string.statistics_top_albums
                                StatisticsDetail.ARTISTS -> Res.string.statistics_top_artists
                            },
                        ),
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, shapes = IconButtonDefaults.shapes()) {
                        Icon(
                            MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(Res.string.back),
                        )
                    }
                },
            )
        },
    ) { scaffoldPadding ->
        val gridState = rememberLazyGridState()
        DragScrollableGrid(
            state = gridState,
            columns = currentGridCells(),
            modifier = Modifier.fillMaxSize().desktopArrowScroll(gridState),
            contentPadding =
                PaddingValues(
                    start = 16.dp,
                    top = scaffoldPadding.calculateTopPadding() + 16.dp,
                    end = 16.dp,
                    bottom = scaffoldPadding.calculateBottomPadding() + contentPadding.calculateBottomPadding() + 16.dp,
                ),
            horizontalArrangement = Arrangement.spacedBy(GridTileSpacing),
            verticalArrangement = Arrangement.spacedBy(GridRowSpacing),
        ) {
            items(items, key = { it.id }) { item ->
                val artworkShape = if (item.circularArtwork) artistArtworkShape(item.id) else RoundedCornerShape(uiEnhanced(6.dp, 12.dp))
                val isTrack = item.id.startsWith("track:")
                Column(
                    Modifier
                        .fillMaxWidth()
                        .then(
                            (onItemClick ?: onPlayItem.takeIf { isTrack })?.let { click ->
                                Modifier.combinedClickable(
                                    enabled = item.isClickable,
                                    onClick = { click(item) },
                                    onLongClick = if (isTrack) onSongMenu?.let { { it(item) } } else null,
                                )
                            } ?: Modifier,
                        ).onSecondaryClick(if (isTrack) onSongMenu?.let { { it(item) } } else null),
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(artworkShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        AsyncImage(
                            url = item.thumbnailUrl,
                            modifier = Modifier.fillMaxSize(),
                            shape = artworkShape,
                        )
                        if (isTrack && onSongMenu != null) {
                            FilledTonalIconButton(
                                onClick = { onSongMenu(item) },
                                modifier = Modifier.align(Alignment.TopEnd),
                                shapes = IconButtonDefaults.shapes(),
                            ) {
                                Icon(MetrolistIcons.Default.MoreVert, stringResource(Res.string.more_options))
                            }
                        }
                        if (isTrack && onPlayItem != null) {
                            FilledTonalIconButton(
                                onClick = { onPlayItem(item) },
                                modifier =
                                    Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(4.dp)
                                        .size(32.dp),
                                shapes = IconButtonDefaults.shapes(),
                            ) {
                                Icon(
                                    MetrolistIcons.Rounded.PlayArrow,
                                    contentDescription = stringResource(Res.string.play),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(item.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                    Text(
                        item.subtitle,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun periodLabel(period: StatisticsPeriod): String =
    when (period) {
        StatisticsPeriod.WEEK -> pluralStringResource(Res.plurals.n_week, 1, 1)
        StatisticsPeriod.MONTH -> pluralStringResource(Res.plurals.n_month, 1, 1)
        StatisticsPeriod.THREE_MONTHS -> pluralStringResource(Res.plurals.n_month, 3, 3)
        StatisticsPeriod.SIX_MONTHS -> pluralStringResource(Res.plurals.n_month, 6, 6)
        StatisticsPeriod.YEAR -> pluralStringResource(Res.plurals.n_year, 1, 1)
        StatisticsPeriod.ALL -> stringResource(Res.string.statistics_lifetime)
    }

@Composable
private fun statisticsDuration(milliseconds: Long): String {
    val hours = milliseconds / 3_600_000
    val minutes = (milliseconds % 3_600_000) / 60_000
    return if (hours > 0) {
        stringResource(Res.string.statistics_duration_hours_minutes, hours, minutes)
    } else {
        stringResource(Res.string.statistics_duration_minutes, minutes)
    }
}

@Composable
private fun playCount(count: Int): String = pluralStringResource(Res.plurals.statistics_plays, count, count)

@Composable
private fun albumCount(count: Int): String = pluralStringResource(Res.plurals.n_album, count, count)

@Composable
private fun artistCount(count: Int): String = pluralStringResource(Res.plurals.n_artist, count, count)

@Composable
private fun StatisticsCarousel(
    title: String,
    items: List<StatisticsItem>,
    onItemClick: (StatisticsItem) -> Unit,
    onPlayItem: ((StatisticsItem) -> Unit)? = null,
    onSongMenu: ((StatisticsItem) -> Unit)? = null,
    onItemVisible: (suspend (StatisticsItem) -> Unit)? = null,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
        )
        if (items.isEmpty()) {
            Text(
                stringResource(Res.string.statistics_no_data),
                modifier = Modifier.padding(horizontal = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val carouselState = rememberLazyListState()
            LazyRow(
                state = carouselState,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .semantics { role = Role.Carousel }
                        .carouselScroll(carouselState),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(GridTileSpacing),
            ) {
                items(items, key = { it.id }) { item ->
                    LaunchedEffect(item.id) { onItemVisible?.invoke(item) }
                    val thumbnailSize = currentGridThumbnailHeight()
                    val isTrack = item.id.startsWith("track:")
                    Column(
                        Modifier
                            .width(thumbnailSize)
                            .combinedClickable(enabled = item.isClickable, role = Role.Button, onClick = {
                                onItemClick(item)
                            }, onLongClick = if (isTrack) onSongMenu?.let { { it(item) } } else null)
                            .onSecondaryClick(if (isTrack) onSongMenu?.let { { it(item) } } else null),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .size(
                                        thumbnailSize,
                                    ).clip(
                                        if (item.circularArtwork) {
                                            artistArtworkShape(
                                                item.id,
                                            )
                                        } else {
                                            RoundedCornerShape(uiEnhanced(8.dp, 12.dp))
                                        },
                                    ),
                            contentAlignment = Alignment.Center,
                        ) {
                            AsyncImage(
                                url = item.thumbnailUrl,
                                modifier = Modifier.fillMaxSize(),
                                shape =
                                    if (item.circularArtwork) {
                                        artistArtworkShape(
                                            item.id,
                                        )
                                    } else {
                                        RoundedCornerShape(uiEnhanced(8.dp, 12.dp))
                                    },
                            )
                            if (isTrack && onSongMenu != null) {
                                FilledTonalIconButton(
                                    onClick = { onSongMenu(item) },
                                    modifier = Modifier.align(Alignment.TopEnd),
                                    shapes = IconButtonDefaults.shapes(),
                                ) {
                                    Icon(MetrolistIcons.Default.MoreVert, stringResource(Res.string.more_options))
                                }
                            }
                            if (isTrack && onPlayItem != null) {
                                FilledTonalIconButton(
                                    onClick = { onPlayItem(item) },
                                    modifier =
                                        Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(4.dp)
                                            .size(32.dp),
                                    shapes = IconButtonDefaults.shapes(),
                                ) {
                                    Icon(
                                        MetrolistIcons.Rounded.PlayArrow,
                                        contentDescription = stringResource(Res.string.play),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                        Text(
                            item.subtitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
