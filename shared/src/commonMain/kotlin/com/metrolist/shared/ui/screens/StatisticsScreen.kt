package com.metrolist.shared.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.albums
import com.metrolist.shared.generated.resources.artists
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.n_album
import com.metrolist.shared.generated.resources.n_artist
import com.metrolist.shared.generated.resources.n_month
import com.metrolist.shared.generated.resources.n_week
import com.metrolist.shared.generated.resources.n_year
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.statistics
import com.metrolist.shared.generated.resources.statistics_activity
import com.metrolist.shared.generated.resources.statistics_detailed
import com.metrolist.shared.generated.resources.statistics_duration_hours_minutes
import com.metrolist.shared.generated.resources.statistics_duration_minutes
import com.metrolist.shared.generated.resources.statistics_hour_eleven_pm
import com.metrolist.shared.generated.resources.statistics_hour_midnight
import com.metrolist.shared.generated.resources.statistics_hour_noon
import com.metrolist.shared.generated.resources.statistics_lifetime
import com.metrolist.shared.generated.resources.statistics_listening_habits
import com.metrolist.shared.generated.resources.statistics_no_data
import com.metrolist.shared.generated.resources.statistics_overview
import com.metrolist.shared.generated.resources.statistics_period_summary
import com.metrolist.shared.generated.resources.statistics_refresh
import com.metrolist.shared.generated.resources.statistics_time
import com.metrolist.shared.generated.resources.statistics_top_albums
import com.metrolist.shared.generated.resources.statistics_top_artists
import com.metrolist.shared.generated.resources.statistics_top_tracks
import com.metrolist.shared.generated.resources.statistics_tracks
import com.metrolist.shared.generated.resources.statistics_weekday_friday_short
import com.metrolist.shared.generated.resources.statistics_weekday_monday_short
import com.metrolist.shared.generated.resources.statistics_weekday_wednesday_short
import com.metrolist.shared.generated.resources.tracks
import com.metrolist.shared.ui.components.ChipShelf
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.components.SegmentedToggle
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.time.Clock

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
)

data class StatisticsUiState(
    val period: StatisticsPeriod = StatisticsPeriod.WEEK,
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
)

@Composable
fun StatisticsScreen(
    state: StatisticsUiState,
    onPeriodSelected: (StatisticsPeriod) -> Unit,
    onRefresh: (() -> Unit)?,
    onItemClick: (StatisticsItem) -> Unit = {},
    onPlayItem: ((StatisticsItem) -> Unit)? = null,
    onNavigateBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    showHeader: Boolean = true,
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        if (showHeader) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onNavigateBack != null) {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(Res.string.back),
                        )
                    }
                }
                Text(
                    stringResource(Res.string.statistics),
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                if (onRefresh != null) {
                    IconButton(onClick = onRefresh, enabled = !state.isLoading) {
                        Icon(
                            MetrolistIcons.Outlined.Refresh,
                            contentDescription = stringResource(Res.string.statistics_refresh),
                        )
                    }
                }
            }
        }

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val useSplitLayout = maxWidth >= 900.dp
            if (state.isLoading) {
                LoadingScreen(Modifier.background(MaterialTheme.colorScheme.surface))
            } else if (useSplitLayout) {
                Row(Modifier.fillMaxSize()) {
                    OverviewPane(state, Modifier.weight(1f).fillMaxHeight())
                    VerticalDivider(Modifier.fillMaxHeight().padding(vertical = 16.dp))
                    DetailedPane(
                        state = state,
                        onPeriodSelected = onPeriodSelected,
                        onItemClick = onItemClick,
                        onPlayItem = onPlayItem,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 8.dp),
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
                        OverviewPane(state, Modifier.weight(1f))
                    } else {
                        DetailedPane(
                            state = state,
                            onPeriodSelected = onPeriodSelected,
                            onItemClick = onItemClick,
                            onPlayItem = onPlayItem,
                            modifier = Modifier.weight(1f),
                        )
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
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            StatisticsCard(stringResource(Res.string.statistics_overview)) {
                SummaryGrid(state)
            }
        }
        item {
            StatisticsCard(stringResource(Res.string.statistics_activity)) {
                ActivityHeatmap(state.dailyStats)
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
    onPeriodSelected: (StatisticsPeriod) -> Unit,
    onItemClick: (StatisticsItem) -> Unit,
    onPlayItem: ((StatisticsItem) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            PeriodChips(state.period, onPeriodSelected)
        }
        item {
            Text(
                stringResource(
                    Res.string.statistics_period_summary,
                    periodLabel(state.period),
                    trackCount(state.totalTracks),
                    statisticsDuration(state.totalTimeMs),
                ),
                modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Medium,
            )
        }
        item {
            StatisticsCarousel(trackCount(state.totalTracks), state.tracks, onItemClick, onPlayItem)
        }
        item {
            StatisticsCarousel(albumCount(state.albumCount), state.albums, onItemClick, onPlayItem)
        }
        item {
            StatisticsCarousel(artistCount(state.artistCount), state.artists, onItemClick, onPlayItem)
        }
    }
}

@Composable
private fun PeriodChips(
    selected: StatisticsPeriod,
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
            SummaryCard(stringResource(Res.string.tracks), animatedTracks.toString(), Modifier.weight(1f))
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
private fun ActivityHeatmap(dailyStats: Map<String, Int>) {
    val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
    val start = remember(today) { today.plus(-(today.dayOfWeek.ordinal + 14 * 7), DateTimeUnit.DAY) }
    val maxCount = dailyStats.values.maxOrNull()?.coerceAtLeast(1) ?: 1

    val anim = remember { Animatable(0f) }
    LaunchedEffect(dailyStats) {
        anim.snapTo(0f)
        anim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        )
    }
    val progress = anim.value

    val activityDescription = "${stringResource(Res.string.statistics_activity)}: ${trackCount(dailyStats.values.sum())}"
    Row(
        Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = activityDescription
            },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(
                stringResource(Res.string.statistics_weekday_monday_short),
                "",
                stringResource(Res.string.statistics_weekday_wednesday_short),
                "",
                stringResource(Res.string.statistics_weekday_friday_short),
                "",
                "",
            ).forEach { label ->
                Box(Modifier.size(width = 28.dp, height = 12.dp), contentAlignment = Alignment.CenterStart) {
                    if (label.isNotEmpty()) Text(label, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly) {
            repeat(15) { week ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(7) { day ->
                        val date = start.plus(week * 7 + day, DateTimeUnit.DAY).toString()
                        val count = dailyStats[date] ?: 0

                        val weekDelay = week * 0.035f
                        val cellProgress = ((progress - weekDelay) / (1f - weekDelay)).coerceIn(0f, 1f)

                        val isWiggling = progress < 0.65f
                        val rawRatio = (count.toFloat() / maxCount).coerceIn(0f, 1f)

                        val targetColor =
                            if (count == 0) {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            } else {
                                lerp(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                    MaterialTheme.colorScheme.primary,
                                    rawRatio,
                                )
                            }

                        val activeColor =
                            if (isWiggling && (week + day + (progress * 20).toInt()) % 4 == 0) {
                                val randomAlpha = (0.2f + 0.6f * sin((progress * 12f + week + day).toDouble()).toFloat().coerceIn(0f, 1f))
                                MaterialTheme.colorScheme.primary.copy(alpha = randomAlpha)
                            } else {
                                targetColor
                            }

                        val color =
                            lerp(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                                activeColor,
                                cellProgress,
                            )

                        Box(
                            Modifier
                                .size(12.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(color),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HourlyActivityChart(hourlyStats: Map<Int, Int>) {
    val maxCount = hourlyStats.values.maxOrNull()?.coerceAtLeast(1) ?: 1

    val anim = remember { Animatable(0f) }
    LaunchedEffect(hourlyStats) {
        anim.snapTo(0f)
        anim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 850, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)),
        )
    }
    val progress = anim.value

    val listeningDescription =
        "${stringResource(Res.string.statistics_listening_habits)}: ${trackCount(hourlyStats.values.sum())}"
    Column(
        modifier =
            Modifier.clearAndSetSemantics {
                contentDescription = listeningDescription
            },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().height(124.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            repeat(24) { hour ->
                val count = hourlyStats[hour] ?: 0
                val targetFraction = (count.toFloat() / maxCount).coerceIn(0.04f, 1f)

                val hourDelay = hour * 0.015f
                val barProgress = ((progress - hourDelay) / (1f - hourDelay)).coerceIn(0f, 1f)

                val wiggle =
                    if (progress < 0.6f) {
                        val phase = (progress * 16f + hour * 1.4f).toDouble()
                        (sin(phase).toFloat() * 0.22f * (1f - progress / 0.6f)).coerceAtLeast(-0.03f)
                    } else {
                        0f
                    }

                val currentFraction = ((targetFraction + wiggle) * barProgress).coerceIn(0.04f, 1f)

                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(currentFraction)
                        .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                        .background(
                            if (count > 0) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                            },
                        ),
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(Res.string.statistics_hour_midnight), style = MaterialTheme.typography.labelSmall)
            Text(stringResource(Res.string.statistics_hour_noon), style = MaterialTheme.typography.labelSmall)
            Text(stringResource(Res.string.statistics_hour_eleven_pm), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
fun StatisticsDetailScreen(
    detail: StatisticsDetail,
    items: List<StatisticsItem>,
    onNavigateBack: () -> Unit,
    onItemClick: (StatisticsItem) -> Unit = {},
    onPlayItem: ((StatisticsItem) -> Unit)? = null,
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
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(Res.string.back),
                        )
                    }
                },
            )
        },
    ) { scaffoldPadding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(140.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    start = 16.dp,
                    top = scaffoldPadding.calculateTopPadding() + 16.dp,
                    end = 16.dp,
                    bottom = scaffoldPadding.calculateBottomPadding() + contentPadding.calculateBottomPadding() + 16.dp,
                ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items, key = { it.id }) { item ->
                val artworkShape = if (item.circularArtwork) CircleShape else RoundedCornerShape(12.dp)
                val isTrack = item.id.startsWith("track:")
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onItemClick(item) }
                        .padding(4.dp),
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
                        if (isTrack && onPlayItem != null) {
                            IconButton(
                                onClick = { onPlayItem(item) },
                                modifier =
                                    Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(4.dp)
                                        .size(32.dp),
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
private fun trackCount(count: Int): String = pluralStringResource(Res.plurals.statistics_tracks, count, count)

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
) {
    val coroutineScope = rememberCoroutineScope()
    val rowScrollState = rememberLazyListState()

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
            LazyRow(
                state = rowScrollState,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .semantics { role = Role.Carousel }
                        .draggable(
                            orientation = Orientation.Horizontal,
                            state =
                                rememberDraggableState { delta ->
                                    coroutineScope.launch {
                                        rowScrollState.scrollBy(-delta)
                                    }
                                },
                        ),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(items, key = { it.id }) { item ->
                    val containerShape = if (item.circularArtwork) RoundedCornerShape(16.dp) else RoundedCornerShape(12.dp)
                    val isTrack = item.id.startsWith("track:")
                    Column(
                        Modifier
                            .width(150.dp)
                            .clip(containerShape)
                            .clickable(role = Role.Button) { onItemClick(item) }
                            .padding(6.dp),
                    ) {
                        Box(
                            modifier = Modifier.size(138.dp).clip(if (item.circularArtwork) CircleShape else RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            AsyncImage(
                                url = item.thumbnailUrl,
                                modifier = Modifier.fillMaxSize(),
                                shape = if (item.circularArtwork) CircleShape else RoundedCornerShape(12.dp),
                            )
                            if (isTrack && onPlayItem != null) {
                                IconButton(
                                    onClick = { onPlayItem(item) },
                                    modifier =
                                        Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(4.dp)
                                            .size(32.dp),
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
