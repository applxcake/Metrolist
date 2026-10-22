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
import com.metrolist.shared.db.historyChanges
import com.metrolist.shared.db.mobileHistoryStatisticsSnapshot
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.listening_times
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.playback.PlaybackController
import com.metrolist.shared.ui.screens.StatisticsItem
import com.metrolist.shared.ui.screens.StatisticsPeriod
import com.metrolist.shared.ui.screens.StatisticsScreen
import com.metrolist.shared.ui.screens.StatisticsUiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.mapLatest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import org.jetbrains.compose.resources.pluralStringResource
import kotlin.time.Clock

@Composable
@OptIn(ExperimentalCoroutinesApi::class)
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
    val snapshot by remember(database, range) {
        database.historyChanges().mapLatest {
            database.mobileHistoryStatisticsSnapshot(range.first + 1, range.second)
        }
    }.collectAsState(null)
    val topSongs = snapshot?.songs.orEmpty().take(100)
    val topArtists = snapshot?.artists.orEmpty().take(100)
    val topAlbums = snapshot?.albums.orEmpty()

    StatisticsScreen(
        state =
            StatisticsUiState(
                period = period,
                isLoading = snapshot == null,
                totalTracks = snapshot?.totals?.playCount ?: 0,
                totalTimeMs = snapshot?.totals?.playTimeMs ?: 0L,
                artistCount = snapshot?.artists?.size ?: 0,
                albumCount = topAlbums.size,
                dailyStats = snapshot?.daily.orEmpty().associate { it.bucket to it.playCount },
                hourlyStats = snapshot?.hourly.orEmpty().associate { it.bucket.toInt() to it.playCount },
                tracks =
                    topSongs.mapIndexed { index, song ->
                        val count = song.playCount
                        StatisticsItem(
                            id = "track:${song.songId}",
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
                            title = "${index + 1}. ${album.name}",
                            subtitle = "${album.artists} · ${pluralStringResource(
                                Res.plurals.listening_times,
                                count,
                                count,
                            )}",
                            thumbnailUrl = album.thumbnailUrl,
                        )
                    },
                artists =
                    topArtists.mapIndexed { index, artist ->
                        val count = artist.playCount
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
            snapshot
                ?.songItems
                ?.firstOrNull { it.id == item.id.removePrefix("track:") }
                ?.let(onSongMenu)
        },
        onPlayItem = { item ->
            val id = item.id.removePrefix("track:")
            snapshot
                ?.songItems
                ?.firstOrNull { it.id == id }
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
