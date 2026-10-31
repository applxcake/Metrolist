/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.metrolist.desktop.history.AlbumStat
import com.metrolist.desktop.history.ArtistStat
import com.metrolist.desktop.history.HistoryRepository
import com.metrolist.desktop.history.HistoryStat
import com.metrolist.desktop.state.app.AppState
import com.metrolist.desktop.state.content.ArtistState
import com.metrolist.desktop.state.content.PlaylistAlbumState
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.desktop.ui.components.SongContextMenu
import com.metrolist.desktop.utils.saveImage
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.listening_times
import com.metrolist.shared.generated.resources.statistics_load_failed
import com.metrolist.shared.generated.resources.statistics_save_image
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.menu.cursorContextMenu
import com.metrolist.shared.ui.menu.rememberCursorContextMenuState
import com.metrolist.shared.ui.screens.StatisticsItem
import com.metrolist.shared.ui.screens.StatisticsPeriod
import com.metrolist.shared.ui.screens.StatisticsScreen
import com.metrolist.shared.ui.screens.StatisticsUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import java.time.ZonedDateTime

@Composable
fun StatsScreen() {
    val exportLabel = stringResource(Res.string.statistics_save_image)
    val songMenu = rememberCursorContextMenuState()
    var menuSong by remember { mutableStateOf<SongItem?>(null) }
    var period by remember { mutableStateOf(StatisticsPeriod.WEEK) }
    var refreshKey by remember { mutableStateOf(0) }
    var songItems by remember { mutableStateOf<Map<String, SongItem>>(emptyMap()) }
    var topSongs by remember { mutableStateOf<List<HistoryStat>>(emptyList()) }
    var topArtists by remember { mutableStateOf<List<ArtistStat>>(emptyList()) }
    var topAlbums by remember { mutableStateOf<List<AlbumStat>>(emptyList()) }
    var totalScrobbles by remember { mutableStateOf(0) }
    var artistCount by remember { mutableStateOf(0) }
    var albumCount by remember { mutableStateOf(0) }
    var totalTimeMs by remember { mutableStateOf(0L) }
    var dailyStats by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var hourlyStats by remember { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    var isLoading by remember { mutableStateOf(true) }
    var hasLoaded by remember { mutableStateOf(false) }
    var loadFailed by remember { mutableStateOf(false) }
    val artistThumbnails = remember { mutableStateMapOf<String, String?>() }
    val artistIds = remember { mutableStateMapOf<String, String>() }
    var artistFallbacks by remember { mutableStateOf<Map<String, String?>>(emptyMap()) }

    LaunchedEffect(period, refreshKey) {
        isLoading = true
        loadFailed = false
        try {
            val (sinceMs, untilMs) = period.range()
            val snapshot = withContext(Dispatchers.IO) { HistoryRepository.getStatisticsSnapshot(sinceMs, untilMs) }
            val songs =
                snapshot.songs.take(500).map {
                    HistoryStat(it.songId, it.title, it.artists, it.album, it.thumbnailUrl, it.playCount, it.lastPlayedAt)
                }
            val artists = snapshot.artists.map { ArtistStat(it.name, it.playCount) }
            val albums = snapshot.albums.map { AlbumStat(it.name, it.artists, it.thumbnailUrl, it.playCount) }
            val totals = snapshot.totals
            topSongs = songs
            songItems = snapshot.songItems.associateBy { it.id }
            topArtists = artists.take(500)
            artistFallbacks =
                topArtists.associate { artist ->
                    artist.name to snapshot.songs.firstOrNull { it.artists.contains(artist.name) }?.thumbnailUrl
                }
            topAlbums = albums.take(500)
            artistCount = artists.size
            albumCount = albums.size
            totalScrobbles = totals.playCount
            totalTimeMs = totals.playTimeMs
            dailyStats = snapshot.daily.associate { it.bucket to it.playCount }
            hourlyStats = snapshot.hourly.associate { it.bucket.toInt() to it.playCount }
            hasLoaded = true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            loadFailed = true
        } finally {
            isLoading = false
        }
    }

    menuSong?.let { song ->
        SongContextMenu(song = song, expanded = songMenu.expanded, offset = songMenu.offset, onDismiss = {
            songMenu.dismiss()
            menuSong =
                null
        })
    }
    StatisticsScreen(
        exportLabel = exportLabel,
        onExport = { saveImage(it, exportLabel, "metrolist-statistics.png") },
        modifier = Modifier.cursorContextMenu(songMenu, openOnSecondaryClick = false),
        state =
            StatisticsUiState(
                period = period,
                totalTracks = totalScrobbles,
                totalTimeMs = totalTimeMs,
                artistCount = artistCount,
                albumCount = albumCount,
                dailyStats = dailyStats,
                hourlyStats = hourlyStats,
                tracks =
                    topSongs.mapIndexed { index, item ->
                        StatisticsItem(
                            id = "track:${item.songId}",
                            title = "${index + 1}. ${item.title}",
                            subtitle = pluralStringResource(Res.plurals.listening_times, item.playCount, item.playCount),
                            thumbnailUrl = item.thumbnailUrl,
                        )
                    },
                albums =
                    topAlbums.mapIndexed { index, item ->
                        StatisticsItem(
                            id = "album:$index:${item.name}",
                            title = "${index + 1}. ${item.name}",
                            subtitle = "${item.artists} ·\u00a0${pluralStringResource(
                                Res.plurals.listening_times,
                                item.playCount,
                                item.playCount,
                            )}",
                            thumbnailUrl = item.thumbnailUrl,
                        )
                    },
                artists =
                    topArtists.mapIndexed { index, item ->
                        StatisticsItem(
                            id = "artist:$index:${item.name}",
                            title = "${index + 1}. ${item.name}",
                            subtitle = pluralStringResource(Res.plurals.listening_times, item.playCount, item.playCount),
                            thumbnailUrl = artistThumbnails[item.name] ?: artistFallbacks[item.name],
                            circularArtwork = true,
                        )
                    },
                isLoading = isLoading,
                hasLoaded = hasLoaded,
                errorMessage = if (loadFailed) stringResource(Res.string.statistics_load_failed) else null,
            ),
        onArtistVisible = { item ->
            val artistName = statisticsArtistName(item.id)
            if (!artistThumbnails.containsKey(artistName)) {
                val match =
                    withContext(Dispatchers.IO) {
                        try {
                            GlobalYouTubeRepository.instance
                                .searchFiltered(artistName, SearchFilter.ARTIST)
                                .items
                                .filterIsInstance<ArtistItem>()
                                .firstOrNull { it.title.equals(artistName, ignoreCase = true) }
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            null
                        }
                    }
                artistThumbnails[artistName] = match?.thumbnail
                match?.let { artistIds[artistName] = it.id }
            }
        },
        onSongMenu = { item ->
            songItems[item.id.removePrefix("track:")]?.let { song ->
                menuSong = song
                songMenu.open()
            }
        },
        onPeriodSelected = {
            if (period != it) {
                isLoading = true
                period = it
            }
        },
        onRefresh = { refreshKey++ },
        showHeader = false,
        onItemClick = { item ->
            when {
                item.id.startsWith("track:") -> {
                    item.id.removePrefix("track:").let(PlayerState::playFromId)
                }

                item.id.startsWith("album:") -> {
                    val index =
                        item.id
                            .removePrefix("album:")
                            .substringBefore(':')
                            .toIntOrNull()
                    val album = index?.let(topAlbums::getOrNull) ?: return@StatisticsScreen
                    val query = "${album.name} ${album.artists}".trim()
                    AppState.scope.launch {
                        val foundId =
                            withContext(Dispatchers.IO) {
                                runCatching {
                                    GlobalYouTubeRepository.instance
                                        .search(query)
                                        .filterIsInstance<AlbumItem>()
                                        .matchingStatisticsAlbum(album)
                                        ?.id
                                }.getOrNull()
                            }
                        if (foundId != null) {
                            PlaylistAlbumState.fetchAlbumData(foundId)
                        }
                    }
                }

                item.id.startsWith("artist:") -> {
                    val artistName = statisticsArtistName(item.id)
                    val cachedId = artistIds[artistName]
                    if (cachedId != null) {
                        ArtistState.fetchArtistData(cachedId)
                    } else {
                        AppState.scope.launch {
                            val foundId =
                                withContext(Dispatchers.IO) {
                                    runCatching {
                                        val filtered =
                                            GlobalYouTubeRepository.instance
                                                .searchFiltered(artistName, SearchFilter.ARTIST)
                                                .items
                                                .filterIsInstance<ArtistItem>()
                                        (
                                            filtered.firstOrNull { it.title.equals(artistName, ignoreCase = true) }
                                                ?: filtered.firstOrNull()
                                        )?.id
                                            ?: GlobalYouTubeRepository.instance
                                                .search(artistName)
                                                .filterIsInstance<ArtistItem>()
                                                .firstOrNull()
                                                ?.id
                                    }.getOrNull()
                                }
                            if (foundId != null) {
                                artistIds[artistName] = foundId
                                ArtistState.fetchArtistData(foundId)
                            }
                        }
                    }
                }
            }
        },
        onPlayItem = { item ->
            if (item.id.startsWith("track:")) {
                item.id.removePrefix("track:").let(PlayerState::playFromId)
            }
        },
    )
}

private fun StatisticsPeriod.range(): Pair<Long, Long> {
    val now = ZonedDateTime.now()
    val start =
        when (this) {
            StatisticsPeriod.WEEK -> now.minusWeeks(1)
            StatisticsPeriod.MONTH -> now.minusMonths(1)
            StatisticsPeriod.THREE_MONTHS -> now.minusMonths(3)
            StatisticsPeriod.SIX_MONTHS -> now.minusMonths(6)
            StatisticsPeriod.YEAR -> now.minusYears(1)
            StatisticsPeriod.ALL -> null
        }
    return (start?.toInstant()?.toEpochMilli() ?: 0L) to now.toInstant().toEpochMilli()
}
