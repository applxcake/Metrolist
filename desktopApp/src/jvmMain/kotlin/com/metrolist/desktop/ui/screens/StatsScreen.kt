/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.ui.components.ChipsRow
import com.metrolist.desktop.utils.AlbumStat
import com.metrolist.desktop.utils.ArtistStat
import com.metrolist.desktop.utils.HistoryEntry
import com.metrolist.desktop.utils.HistoryRepository
import com.metrolist.desktop.utils.HistoryStat
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

private enum class StatPeriod(val label: String) {
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    LAST_48H("Last 48h"),
    WEEK("Past week"),
    MONTH("Past month"),
    THREE_MONTHS("Past 3 months"),
    ALL("All time");

    fun getRange(): Pair<Long, Long> {
        val now = ZonedDateTime.now()
        val todayStart = now.toLocalDate().atStartOfDay(now.zone)
        return when (this) {
            TODAY -> todayStart.toInstant().toEpochMilli() to now.toInstant().toEpochMilli()
            YESTERDAY -> {
                val yesterdayStart = todayStart.minusDays(1)
                yesterdayStart.toInstant().toEpochMilli() to todayStart.toInstant().toEpochMilli() - 1
            }

            LAST_48H -> now.minusHours(48).toInstant().toEpochMilli() to now.toInstant().toEpochMilli()
            WEEK -> now.minusWeeks(1).toInstant().toEpochMilli() to now.toInstant().toEpochMilli()
            MONTH -> now.minusMonths(1).toInstant().toEpochMilli() to now.toInstant().toEpochMilli()
            THREE_MONTHS -> now.minusMonths(3).toInstant().toEpochMilli() to now.toInstant().toEpochMilli()
            ALL -> 0L to now.toInstant().toEpochMilli()
        }
    }
}

@Composable
fun StatsScreen(colorScheme: ColorScheme) {
    var period by remember { mutableStateOf(StatPeriod.MONTH) }
    var topSongs by remember { mutableStateOf<List<HistoryStat>>(emptyList()) }
    var topArtists by remember { mutableStateOf<List<ArtistStat>>(emptyList()) }
    var topAlbums by remember { mutableStateOf<List<AlbumStat>>(emptyList()) }
    var totalScrobbles by remember { mutableStateOf(0) }
    var totalTimeMs by remember { mutableStateOf(0L) }
    var dailyStats by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var hourlyStats by remember { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    var recentScrobbles by remember { mutableStateOf<List<HistoryEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(period) {
        isLoading = true
        val (sinceMs, untilMs) = period.getRange()
        val songs = withContext(Dispatchers.IO) { HistoryRepository.getMostPlayed(50, sinceMs, untilMs) }
        val artists = withContext(Dispatchers.IO) { HistoryRepository.getArtistStats(50, sinceMs, untilMs) }
        val albums = withContext(Dispatchers.IO) { HistoryRepository.getAlbumStats(50, sinceMs, untilMs) }
        val allRecent = withContext(Dispatchers.IO) { HistoryRepository.getRecentHistorySince(sinceMs, untilMs, 10000) }
        val daily = withContext(Dispatchers.IO) { HistoryRepository.getScrobblesPerDay(sinceMs, untilMs) }
        val hourly = withContext(Dispatchers.IO) { HistoryRepository.getScrobblesPerHour(sinceMs, untilMs) }
        val recent = withContext(Dispatchers.IO) { HistoryRepository.getRecentHistory(20) }
        topSongs = songs
        topArtists = artists
        topAlbums = albums
        totalScrobbles = allRecent.size
        totalTimeMs = allRecent.sumOf { (it.duration ?: 0L) * 1000L }
        dailyStats = daily
        hourlyStats = hourly
        recentScrobbles = recent
        isLoading = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp, end = 16.dp),
            colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant.copy(alpha = 0.35f)),
            shape = RoundedCornerShape(24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Stats",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black,
                        color = colorScheme.onSurface,
                    )
                    Text(
                        "Listening overview for ${period.label.lowercase()}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = colorScheme.primaryContainer),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(
                        period.label,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onPrimaryContainer,
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        ChipsRow(
            chips = StatPeriod.entries.map { it to it.label },
            currentValue = period,
            onValueUpdate = { period = it },
        )

        when {
            isLoading -> {
                LoadingScreen()
            }

            topSongs.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant.copy(alpha = 0.25f)),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
                        ) {
                            Icon(
                                MetrolistIcons.Default.Whatshot,
                                null,
                                modifier = Modifier.size(56.dp),
                                tint = colorScheme.primary.copy(alpha = 0.6f),
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "No data for this period",
                                color = colorScheme.onSurface,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "Try a wider range to see your listening history.",
                                color = colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant.copy(alpha = 0.22f)),
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                SectionHeader("Overview", MetrolistIcons.Default.Whatshot, colorScheme)
                                SummaryStatsGrid(
                                    totalScrobbles,
                                    topArtists.size,
                                    topAlbums.size,
                                    totalTimeMs,
                                    colorScheme
                                )
                            }
                        }
                    }

                    if (recentScrobbles.isNotEmpty() && (period == StatPeriod.TODAY || period == StatPeriod.ALL || period == StatPeriod.LAST_48H)) {
                        item {
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant.copy(alpha = 0.18f)),
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    SectionHeader("Recent Scrobbles", MetrolistIcons.Default.History, colorScheme)
                                    recentScrobbles.take(5).forEachIndexed { idx, entry ->
                                        RecentScrobbleRow(entry, colorScheme)
                                        if (idx < 4 && idx < recentScrobbles.size - 1) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(start = 40.dp),
                                                thickness = 0.5.dp,
                                                color = colorScheme.outlineVariant.copy(alpha = 0.5f),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (dailyStats.size > 1) {
                        item {
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant.copy(alpha = 0.18f)),
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    ActivityHeatmap(dailyStats, colorScheme)
                                }
                            }
                        }
                    }

                    if (hourlyStats.isNotEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant.copy(alpha = 0.18f)),
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    HourlyActivityChart(hourlyStats, colorScheme)
                                }
                            }
                        }
                    }

                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant.copy(alpha = 0.18f)),
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                SectionHeader("Top Tracks", MetrolistIcons.Default.MusicNote, colorScheme)
                                topSongs.take(10).forEachIndexed { idx, stat ->
                                    StatSongRow(idx + 1, stat, colorScheme)
                                    if (idx < 9 && idx < topSongs.size - 1) HorizontalDivider(
                                        modifier = Modifier.padding(start = 40.dp),
                                        thickness = 0.5.dp,
                                        color = colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    )
                                }
                            }
                        }
                    }

                    if (topAlbums.isNotEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant.copy(alpha = 0.18f)),
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    SectionHeader("Top Albums", MetrolistIcons.Default.Album, colorScheme)
                                    topAlbums.take(10).forEachIndexed { idx, album ->
                                        AlbumStatRow(idx + 1, album, colorScheme)
                                        if (idx < 9 && idx < topAlbums.size - 1) HorizontalDivider(
                                            modifier = Modifier.padding(start = 40.dp),
                                            thickness = 0.5.dp,
                                            color = colorScheme.outlineVariant.copy(alpha = 0.5f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (topArtists.isNotEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant.copy(alpha = 0.18f)),
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    SectionHeader("Top Artists", MetrolistIcons.Default.Person, colorScheme)
                                    topArtists.take(10).forEachIndexed { idx, artist ->
                                        ArtistStatRow(idx + 1, artist, colorScheme)
                                        if (idx < 9 && idx < topArtists.size - 1) HorizontalDivider(
                                            modifier = Modifier.padding(start = 40.dp),
                                            thickness = 0.5.dp,
                                            color = colorScheme.outlineVariant.copy(alpha = 0.5f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    colorScheme: ColorScheme
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 12.dp)) {
        Icon(icon, null, modifier = Modifier.size(20.dp), tint = colorScheme.primary)
        Spacer(Modifier.width(8.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = colorScheme.onSurface,
        )
    }
}

@Composable
private fun SummaryStatsGrid(
    totalScrobbles: Int,
    artistCount: Int,
    albumCount: Int,
    totalTimeMs: Long,
    colorScheme: ColorScheme
) {
    val hours = totalTimeMs / 3_600_000
    val minutes = (totalTimeMs % 3_600_000) / 60_000
    val timeStr = if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(
                "Scrobbles",
                totalScrobbles.toString(),
                MetrolistIcons.Default.History,
                colorScheme,
                Modifier.weight(1f)
            )
            StatCard("Play Time", timeStr, MetrolistIcons.Default.Whatshot, colorScheme, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Artists", artistCount.toString(), MetrolistIcons.Default.Person, colorScheme, Modifier.weight(1f))
            StatCard("Albums", albumCount.toString(), MetrolistIcons.Default.Album, colorScheme, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ActivityHeatmap(dailyStats: Map<String, Int>, colorScheme: ColorScheme) {
    val maxScrobbles = dailyStats.values.maxOrNull() ?: 1
    val today = LocalDate.now()
    val startDate = today.minusWeeks(26).with(java.time.DayOfWeek.MONDAY)

    Column {
        SectionHeader("Activity", MetrolistIcons.Default.Whatshot, colorScheme)
        Card(
            colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant.copy(alpha = 0.2f)),
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(Modifier.padding(16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                // Simplified heatmap: 26 weeks, 7 days each
                for (w in 0 until 27) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (d in 0 until 7) {
                            val date = startDate.plusWeeks(w.toLong()).plusDays(d.toLong())
                            val dateStr = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
                            val count = dailyStats[dateStr] ?: 0
                            val color = if (count == 0) {
                                colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            } else {
                                lerp(
                                    colorScheme.primary.copy(alpha = 0.2f),
                                    colorScheme.primary,
                                    (count.toFloat() / maxScrobbles).coerceIn(0f, 1f)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(color)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HourlyActivityChart(hourlyStats: Map<Int, Int>, colorScheme: ColorScheme) {
    val maxCount = hourlyStats.values.maxOrNull() ?: 1

    Column {
        SectionHeader("Listening Habits", MetrolistIcons.Default.History, colorScheme)
        Card(
            colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant.copy(alpha = 0.2f)),
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(
                Modifier.padding(16.dp).fillMaxWidth().height(80.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                for (h in 0..23) {
                    val count = hourlyStats[h] ?: 0
                    val heightFactor = count.toFloat() / maxCount

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(heightFactor.coerceIn(0.05f, 1f))
                            .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                            .background(if (count > 0) colorScheme.primary else colorScheme.outlineVariant.copy(alpha = 0.3f))
                    )
                }
            }
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("12 AM", style = MaterialTheme.typography.labelSmall, color = colorScheme.onSurfaceVariant)
                Text("12 PM", style = MaterialTheme.typography.labelSmall, color = colorScheme.onSurfaceVariant)
                Text("11 PM", style = MaterialTheme.typography.labelSmall, color = colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun lerp(start: Color, stop: Color, fraction: Float): Color {
    return Color(
        red = start.red + (stop.red - start.red) * fraction,
        green = start.green + (stop.green - start.green) * fraction,
        blue = start.blue + (stop.blue - start.blue) * fraction,
        alpha = start.alpha + (stop.alpha - start.alpha) * fraction
    )
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant.copy(alpha = 0.3f)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, modifier = Modifier.size(16.dp), tint = colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.labelMedium, color = colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
                color = colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun RecentScrobbleRow(
    entry: HistoryEntry,
    colorScheme: ColorScheme,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { PlayerState.playFromId(entry.songId) }
                .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            url = entry.thumbnailUrl ?: "",
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(6.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                entry.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                entry.artists,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            formatTimestamp(entry.playedAt),
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        )
    }
}

private fun formatTimestamp(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - timestamp
    return when {
        diff < 60_000 -> "Just now"
        diff < 3600_000 -> "${diff / 60_000}m ago"
        diff < 86400_000 -> "${diff / 3600_000}h ago"
        else -> {
            val date = java.time.Instant.ofEpochMilli(timestamp).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
            val today = LocalDate.now()
            if (date.isEqual(today.minusDays(1))) "Yesterday"
            else date.format(DateTimeFormatter.ofPattern("MMM d"))
        }
    }
}

@Composable
private fun StatSongRow(
    rank: Int,
    stat: HistoryStat,
    colorScheme: ColorScheme,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { PlayerState.playFromId(stat.songId) }
                .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "$rank",
            style = MaterialTheme.typography.labelMedium,
            color = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.width(28.dp),
            fontWeight = FontWeight.Bold,
        )
        AsyncImage(
            url = stat.thumbnailUrl ?: "",
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                stat.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stat.artists,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                "${stat.playCount}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = colorScheme.primary,
            )
            Text(
                "plays",
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            )
        }
    }
}

@Composable
private fun AlbumStatRow(
    rank: Int,
    album: AlbumStat,
    colorScheme: ColorScheme,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "$rank",
            style = MaterialTheme.typography.labelMedium,
            color = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.width(28.dp),
            fontWeight = FontWeight.Bold,
        )
        AsyncImage(
            url = album.thumbnailUrl ?: "",
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                album.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                album.artists,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                "${album.playCount}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = colorScheme.primary,
            )
            Text(
                "plays",
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            )
        }
    }
}

@Composable
private fun ArtistStatRow(
    rank: Int,
    artist: ArtistStat,
    colorScheme: ColorScheme,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "$rank",
            style = MaterialTheme.typography.labelMedium,
            color = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.width(28.dp),
            fontWeight = FontWeight.Bold,
        )
        Text(
            artist.name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Column(horizontalAlignment = Alignment.End) {
            Text(
                "${artist.playCount}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = colorScheme.primary,
            )
            Text(
                "plays",
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            )
        }
    }
}
