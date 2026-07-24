package com.metrolist.shared.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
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
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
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

data class StatisticsScreenText(
    val title: String,
    val back: String,
    val refresh: String,
    val overview: String,
    val detailed: String,
    val activity: String,
    val listeningHabits: String,
    val tracks: String,
    val time: String,
    val artists: String,
    val albums: String,
    val noData: String,
    val periodLabels: Map<StatisticsPeriod, String>,
    val mondayShort: String,
    val wednesdayShort: String,
    val fridayShort: String,
    val midnight: String,
    val noon: String,
    val elevenPm: String,
    val formatDuration: (Long) -> String,
    val formatTrackCount: (Int) -> String,
    val formatAlbumCount: (Int) -> String,
    val formatArtistCount: (Int) -> String,
    val formatPeriodSummary: (String, String, String) -> String,
)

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
    text: StatisticsScreenText,
    state: StatisticsUiState,
    onPeriodSelected: (StatisticsPeriod) -> Unit,
    onRefresh: () -> Unit,
    onItemClick: (StatisticsItem) -> Unit = {},
    onNavigateBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onNavigateBack != null) {
                IconButton(onClick = onNavigateBack) {
                    Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = text.back)
                }
            }
            Text(
                text.title,
                modifier = Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            IconButton(onClick = onRefresh, enabled = !state.isLoading) {
                Icon(MetrolistIcons.Outlined.Refresh, contentDescription = text.refresh)
            }
        }

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val useSplitLayout = maxWidth >= 900.dp
            if (state.isLoading) {
                LoadingScreen(Modifier.background(MaterialTheme.colorScheme.surface))
            } else if (useSplitLayout) {
                Row(Modifier.fillMaxSize()) {
                    OverviewPane(text, state, Modifier.weight(1f).fillMaxHeight())
                    VerticalDivider(Modifier.fillMaxHeight().padding(vertical = 16.dp))
                    DetailedPane(
                        text = text,
                        state = state,
                        onPeriodSelected = onPeriodSelected,
                        onItemClick = onItemClick,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    PrimaryTabRow(selectedTabIndex = selectedTab) {
                        listOf(text.overview, text.detailed).forEachIndexed { index, title ->
                            Tab(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                text = { Text(title) },
                            )
                        }
                    }
                    if (selectedTab == 0) {
                        OverviewPane(text, state, Modifier.weight(1f))
                    } else {
                        DetailedPane(text, state, onPeriodSelected, onItemClick, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewPane(
    text: StatisticsScreenText,
    state: StatisticsUiState,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            StatisticsCard(text.overview) {
                SummaryGrid(text, state)
            }
        }
        item {
            StatisticsCard(text.activity) {
                ActivityHeatmap(text, state.dailyStats)
            }
        }
        item {
            StatisticsCard(text.listeningHabits) {
                HourlyActivityChart(text, state.hourlyStats)
            }
        }
    }
}

@Composable
private fun DetailedPane(
    text: StatisticsScreenText,
    state: StatisticsUiState,
    onPeriodSelected: (StatisticsPeriod) -> Unit,
    onItemClick: (StatisticsItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            PeriodChips(text, state.period, onPeriodSelected)
        }
        item {
            Text(
                text.formatPeriodSummary(
                    text.periodLabels.getValue(state.period),
                    text.formatTrackCount(state.totalTracks),
                    text.formatDuration(state.totalTimeMs),
                ),
                modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Medium,
            )
        }
        item {
            StatisticsCarousel(text.formatTrackCount(state.totalTracks), state.tracks, onItemClick, text.noData)
        }
        item {
            StatisticsCarousel(text.formatAlbumCount(state.albumCount), state.albums, onItemClick, text.noData)
        }
        item {
            StatisticsCarousel(text.formatArtistCount(state.artistCount), state.artists, onItemClick, text.noData)
        }
    }
}

@Composable
private fun PeriodChips(
    text: StatisticsScreenText,
    selected: StatisticsPeriod,
    onSelected: (StatisticsPeriod) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(StatisticsPeriod.entries) { period ->
            FilterChip(
                selected = selected == period,
                onClick = { onSelected(period) },
                label = { Text(text.periodLabels.getValue(period)) },
                shape = RoundedCornerShape(50),
                border = null,
                colors =
                    FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
            )
        }
    }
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
private fun SummaryGrid(
    text: StatisticsScreenText,
    state: StatisticsUiState,
) {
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
            SummaryCard(text.tracks, animatedTracks.toString(), Modifier.weight(1f))
            SummaryCard(text.time, text.formatDuration(animatedTimeMs), Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryCard(text.artists, animatedArtists.toString(), Modifier.weight(1f))
            SummaryCard(text.albums, animatedAlbums.toString(), Modifier.weight(1f))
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
private fun ActivityHeatmap(
    text: StatisticsScreenText,
    dailyStats: Map<String, Int>,
) {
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

    Row(
        Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = "${text.activity}: ${text.formatTrackCount(dailyStats.values.sum())}"
            },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(text.mondayShort, "", text.wednesdayShort, "", text.fridayShort, "", "").forEach { label ->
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
private fun HourlyActivityChart(
    text: StatisticsScreenText,
    hourlyStats: Map<Int, Int>,
) {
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

    Column(
        modifier =
            Modifier.clearAndSetSemantics {
                contentDescription = "${text.listeningHabits}: ${text.formatTrackCount(hourlyStats.values.sum())}"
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
            Text(text.midnight, style = MaterialTheme.typography.labelSmall)
            Text(text.noon, style = MaterialTheme.typography.labelSmall)
            Text(text.elevenPm, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun StatisticsCarousel(
    title: String,
    items: List<StatisticsItem>,
    onItemClick: (StatisticsItem) -> Unit,
    noDataText: String,
) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
        )
        if (items.isEmpty()) {
            Text(
                noDataText,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            LazyRow(
                modifier = Modifier.semantics { role = Role.Carousel },
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(items.take(12), key = { it.id }) { item ->
                    val containerShape = if (item.circularArtwork) RoundedCornerShape(16.dp) else RoundedCornerShape(12.dp)
                    Column(
                        Modifier
                            .width(150.dp)
                            .clip(containerShape)
                            .clickable(role = Role.Button) { onItemClick(item) }
                            .padding(6.dp),
                    ) {
                        val shape = if (item.circularArtwork) CircleShape else RoundedCornerShape(12.dp)
                        AsyncImage(
                            url = item.thumbnailUrl,
                            modifier = Modifier.size(138.dp).clip(shape),
                            shape = shape,
                        )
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
