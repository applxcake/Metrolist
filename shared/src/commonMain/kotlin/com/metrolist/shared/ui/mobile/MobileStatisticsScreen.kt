@file:Suppress("FunctionName")

package com.metrolist.shared.ui.mobile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.knownPlayTimeMs
import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.db.historyAlbumStats
import com.metrolist.shared.db.historyArtistStats
import com.metrolist.shared.db.historySongStats
import com.metrolist.shared.db.visibleHistoryEvents
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.listening_times
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.playback.PlaybackController
import com.metrolist.shared.ui.screens.StatisticsItem
import com.metrolist.shared.ui.screens.StatisticsPeriod
import com.metrolist.shared.ui.screens.StatisticsScreen
import com.metrolist.shared.ui.screens.StatisticsUiState
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.pluralStringResource
import kotlin.time.Clock

@Composable
internal fun MobileStatisticsScreen(
    database: MusicDatabase,
    playbackController: PlaybackController,
    onBack: () -> Unit,
    onSongMenu: (SongItem) -> Unit,
    onBrowse: (MobileBrowseDestination) -> Unit,
    onAlbumClick: (String, String) -> Unit = { id, title -> onBrowse(MobileBrowseDestination(id, null, title)) },
    onArtistClick: (String, String) -> Unit = { id, name -> onBrowse(MobileBrowseDestination(id, null, name)) },
    modifier: Modifier = Modifier,
) {
    var period by remember { mutableStateOf(StatisticsPeriod.WEEK) }
    var refreshKey by remember { mutableIntStateOf(0) }
    val range = remember(period, refreshKey) { period.epochRange() }
    val events by remember(database) { database.dao().events().visibleHistoryEvents() }.collectAsState(emptyList())
    val rows =
        remember(events, range) {
            events.filter {
                val timestamp =
                    it.event.timestamp
                        .toInstant(TimeZone.UTC)
                        .toEpochMilliseconds()
                timestamp > range.first && timestamp <= range.second
            }
        }
    val topSongs = remember(rows) { historySongStats(rows).take(100) }
    val topArtists = remember(rows) { historyArtistStats(rows).take(100) }
    val topAlbums = remember(rows) { historyAlbumStats(rows) }
    val zone = TimeZone.currentSystemDefault()

    StatisticsScreen(
        state =
            StatisticsUiState(
                period = period,
                totalTracks = rows.size,
                totalTimeMs = rows.sumOf { it.event.knownPlayTimeMs },
                artistCount = rows.flatMap { it.song.artists }.distinctBy { it.id }.size,
                albumCount = topAlbums.size,
                dailyStats =
                    rows
                        .groupingBy {
                            it.event.timestamp
                                .toInstant(TimeZone.UTC)
                                .toLocalDateTime(zone)
                                .date
                                .toString()
                        }.eachCount(),
                hourlyStats =
                    rows
                        .groupingBy {
                            it.event.timestamp
                                .toInstant(TimeZone.UTC)
                                .toLocalDateTime(zone)
                                .hour
                        }.eachCount(),
                tracks =
                    topSongs.mapIndexed { index, (song, count) ->
                        StatisticsItem(
                            id = "track:${song.id}",
                            title = "${index + 1}. ${song.title}",
                            subtitle = pluralStringResource(Res.plurals.listening_times, count, count),
                            thumbnailUrl = song.thumbnailUrl,
                        )
                    },
                albums =
                    topAlbums.mapIndexed { index, album ->
                        val count = album.playCount
                        StatisticsItem(
                            id = "album:${album.id}",
                            title = "${index + 1}. ${album.title}",
                            subtitle = "${album.artists.joinToString(", ") { it.name }} · ${pluralStringResource(
                                Res.plurals.listening_times,
                                count,
                                count,
                            )}",
                            thumbnailUrl = album.thumbnailUrl,
                        )
                    },
                artists =
                    topArtists.mapIndexed { index, (artist, count) ->
                        StatisticsItem(
                            id = "artist:${artist.id}",
                            title = "${index + 1}. ${artist.name}",
                            subtitle = pluralStringResource(Res.plurals.listening_times, count, count),
                            thumbnailUrl = artist.thumbnailUrl,
                            circularArtwork = true,
                        )
                    },
            ),
        onPeriodSelected = { period = it },
        onRefresh = { refreshKey++ },
        onItemClick = { item ->
            when {
                item.id.startsWith("album:") -> {
                    onAlbumClick(item.id.removePrefix("album:"), item.title.substringAfter(". "))
                }

                item.id.startsWith("artist:") -> {
                    onArtistClick(item.id.removePrefix("artist:"), item.title.substringAfter(". "))
                }
            }
        },
        onSongMenu = { item ->
            topSongs
                .firstOrNull { it.first.id == item.id.removePrefix("track:") }
                ?.first
                ?.toSongItem()
                ?.let(onSongMenu)
        },
        onPlayItem = { item ->
            val id = item.id.removePrefix("track:")
            topSongs
                .firstOrNull { it.first.id == id }
                ?.first
                ?.toSongItem()
                ?.let(playbackController::play)
        },
        onNavigateBack = onBack,
        modifier = modifier,
    )
}

private fun StatisticsPeriod.epochRange(): Pair<Long, Long> {
    val now = Clock.System.now()
    val zone = TimeZone.currentSystemDefault()
    val start =
        when (this) {
            StatisticsPeriod.WEEK -> now.minus(1, DateTimeUnit.WEEK, zone)
            StatisticsPeriod.MONTH -> now.minus(1, DateTimeUnit.MONTH, zone)
            StatisticsPeriod.THREE_MONTHS -> now.minus(3, DateTimeUnit.MONTH, zone)
            StatisticsPeriod.SIX_MONTHS -> now.minus(6, DateTimeUnit.MONTH, zone)
            StatisticsPeriod.YEAR -> now.minus(1, DateTimeUnit.YEAR, zone)
            StatisticsPeriod.ALL -> null
        }
    return (start?.toEpochMilliseconds() ?: 0L) to now.toEpochMilliseconds()
}
