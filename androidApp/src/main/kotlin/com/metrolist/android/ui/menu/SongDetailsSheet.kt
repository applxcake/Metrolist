/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.android.data.PlayHistoryRepository
import com.metrolist.android.data.SongListeningStats
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.ui.utils.numberFormatter
import com.metrolist.shared.api.SongPlayerInformation
import com.metrolist.shared.api.SongWatchInformation
import com.metrolist.shared.db.daos.DatabaseDao
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.album
import com.metrolist.shared.generated.resources.artist
import com.metrolist.shared.generated.resources.bitrate
import com.metrolist.shared.generated.resources.bitrate_value
import com.metrolist.shared.generated.resources.cached_audio
import com.metrolist.shared.generated.resources.client
import com.metrolist.shared.generated.resources.codecs
import com.metrolist.shared.generated.resources.description
import com.metrolist.shared.generated.resources.details
import com.metrolist.shared.generated.resources.duration
import com.metrolist.shared.generated.resources.explicit
import com.metrolist.shared.generated.resources.file_size
import com.metrolist.shared.generated.resources.hours
import com.metrolist.shared.generated.resources.information
import com.metrolist.shared.generated.resources.itag
import com.metrolist.shared.generated.resources.likes
import com.metrolist.shared.generated.resources.listening_times
import com.metrolist.shared.generated.resources.loading
import com.metrolist.shared.generated.resources.local_file
import com.metrolist.shared.generated.resources.loudness
import com.metrolist.shared.generated.resources.loudness_value
import com.metrolist.shared.generated.resources.media_id
import com.metrolist.shared.generated.resources.mime_type
import com.metrolist.shared.generated.resources.minutes_short
import com.metrolist.shared.generated.resources.no
import com.metrolist.shared.generated.resources.no_song_selected
import com.metrolist.shared.generated.resources.profile
import com.metrolist.shared.generated.resources.sample_rate
import com.metrolist.shared.generated.resources.sample_rate_value
import com.metrolist.shared.generated.resources.seconds_short
import com.metrolist.shared.generated.resources.source
import com.metrolist.shared.generated.resources.statistics
import com.metrolist.shared.generated.resources.subscribers
import com.metrolist.shared.generated.resources.title
import com.metrolist.shared.generated.resources.total_listening
import com.metrolist.shared.generated.resources.total_time_listening
import com.metrolist.shared.generated.resources.unavailable
import com.metrolist.shared.generated.resources.unknown
import com.metrolist.shared.generated.resources.views
import com.metrolist.shared.generated.resources.volume
import com.metrolist.shared.generated.resources.yes
import com.metrolist.shared.generated.resources.youtube_music
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.displayName
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.utils.rememberFileSizeFormatter
import com.metrolist.shared.utils.formatDuration
import com.metrolist.shared.utils.formatLoudness
import com.metrolist.shared.youtube.playback.PlaybackResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import java.text.DecimalFormat
import kotlin.math.roundToInt
import com.metrolist.shared.ui.components.rememberModalSheetState as rememberBottomSheetState

@Suppress("DEPRECATION")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongDetailsSheet(
    song: SongItem?,
    playbackResource: PlaybackResource? = null,
    volume: Float? = null,
    onDismiss: () -> Unit,
) {
    val formatFileSize = rememberFileSizeFormatter()
    val sheetState = rememberBottomSheetState(SheetValue.Hidden)

    AdaptiveModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        if (song == null) {
            Text(
                text = stringResource(Res.string.no_song_selected),
                modifier = Modifier.padding(24.dp),
                style = MaterialTheme.typography.bodyLarge,
            )
            return@AdaptiveModalBottomSheet
        }

        val runtimeResource = playbackResource?.takeIf { it.videoId == song.id }
        val historyRepository: PlayHistoryRepository = koinInject()
        val databaseDao: DatabaseDao = koinInject()
        val localSong by databaseDao.song(song.id).collectAsState(initial = null)
        var listeningStats by remember(song.id) { mutableStateOf(SongListeningStats(0, 0L)) }
        var playerInformation by remember(song.id) { mutableStateOf<SongPlayerInformation?>(null) }
        var watchInformation by remember(song.id) { mutableStateOf<SongWatchInformation?>(null) }
        var playerInformationLoading by remember(song.id) { mutableStateOf(true) }
        var watchInformationLoading by remember(song.id) { mutableStateOf(true) }

        LaunchedEffect(song.id) {
            listeningStats = historyRepository.getSongListeningStats(song.id)
        }

        LaunchedEffect(song.id) {
            playerInformationLoading = true
            playerInformation = GlobalYouTubeRepository.instance.getSongPlayerInformation(song.id)
            playerInformationLoading = false
        }

        LaunchedEffect(song.id) {
            watchInformationLoading = true
            watchInformation = GlobalYouTubeRepository.instance.getSongWatchInformation(song.id)
            watchInformationLoading = false
        }

        val storedSong = localSong?.song
        val storedFormat = localSong?.format
        val title = storedSong?.title ?: song.title
        val artistText =
            localSong
                ?.orderedArtists
                ?.joinToString(", ") { it.name }
                ?.takeIf { it.isNotBlank() }
                ?: song.artists.joinToString(", ") { it.displayName }.ifBlank { stringResource(Res.string.unknown) }
        val albumText = storedSong?.albumName ?: localSong?.album?.title ?: song.album?.name
        val duration = storedSong?.duration?.takeIf { it >= 0 }?.toLong() ?: song.duration
        val durationText = duration?.takeIf { it > 0 }?.let { formatDuration(it * 1000) }
        val thumbnail = storedSong?.thumbnailUrl ?: song.thumbnail
        val isExplicit = storedSong?.explicit ?: song.isExplicit
        val fileSize = runtimeResource?.contentLengthBytes ?: storedFormat?.contentLength?.takeIf { it > 0L }
        val loudnessDb = runtimeResource?.loudnessDb ?: storedFormat?.loudnessDb
        val details =
            buildList {
                add(stringResource(Res.string.title) to title)
                add(stringResource(Res.string.artist) to artistText)
                albumText?.takeIf { it.isNotBlank() }?.let { add(stringResource(Res.string.album) to it) }
                durationText?.let { add(stringResource(Res.string.duration) to it) }
                add(stringResource(Res.string.media_id) to song.id)
                add(stringResource(Res.string.explicit) to stringResource(if (isExplicit) Res.string.yes else Res.string.no))
                runtimeResource?.let { add(stringResource(Res.string.source) to streamSource(it)) }
                runtimeResource?.clientName?.takeIf { it.isNotBlank() && it != "unknown" }?.let {
                    add(
                        stringResource(Res.string.client) to it,
                    )
                }
                runtimeResource?.profileId?.takeIf { it.isNotBlank() && it != "unknown" }?.let {
                    add(
                        stringResource(Res.string.profile) to it,
                    )
                }
                (runtimeResource?.itag ?: storedFormat?.itag)?.let { add(stringResource(Res.string.itag) to it.toString()) }
                (runtimeResource?.mimeType ?: storedFormat?.mimeType)?.takeIf { it.isNotBlank() }?.let {
                    add(stringResource(Res.string.mime_type) to it)
                }
                (runtimeResource?.codecs ?: storedFormat?.codecs)?.takeIf { it.isNotBlank() }?.let {
                    add(stringResource(Res.string.codecs) to it)
                }
                (runtimeResource?.bitrate ?: storedFormat?.bitrate)?.takeIf { it > 0 }?.let {
                    add(stringResource(Res.string.bitrate) to stringResource(Res.string.bitrate_value, it / 1000))
                }
                (runtimeResource?.sampleRate ?: storedFormat?.sampleRate)?.takeIf { it > 0 }?.let {
                    add(stringResource(Res.string.sample_rate) to stringResource(Res.string.sample_rate_value, it))
                }
                loudnessDb?.let {
                    add(
                        stringResource(Res.string.loudness) to stringResource(Res.string.loudness_value, formatLoudness(it)),
                    )
                }
                if (runtimeResource != null && volume != null) {
                    add(stringResource(Res.string.volume) to "${(volume * 100).roundToInt().coerceIn(0, 100)}%")
                }
                fileSize?.let { add(stringResource(Res.string.file_size) to formatFileSize(it)) }
            }
        val information =
            run {
                val displayArtist =
                    artistText.takeUnless { it == stringResource(Res.string.unknown) }
                        ?: watchInformation?.artist
                        ?: playerInformation?.artist
                val views = watchInformation?.viewCount ?: playerInformation?.viewCount
                val likes = watchInformation?.likeCount
                buildList {
                    add(stringResource(Res.string.subscribers) to detailValue(watchInformation?.subscriberCount, watchInformationLoading))
                    add(
                        stringResource(Res.string.views) to
                            detailCount(views, playerInformationLoading || watchInformationLoading),
                    )
                    add(stringResource(Res.string.likes) to detailCount(likes, watchInformationLoading))
                    add(
                        stringResource(Res.string.artist) to
                            detailValue(displayArtist, playerInformationLoading || watchInformationLoading),
                    )
                    add(stringResource(Res.string.description) to detailValue(watchInformation?.description, watchInformationLoading))
                }
            }

        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding =
                PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = 16.dp + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding(),
                ),
        ) {
            item {
                SongDetailsHeader(
                    title = title,
                    subtitle = artistText,
                    thumbnail = thumbnail,
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))
            }

            item {
                SongDetailsSection(
                    title = stringResource(Res.string.statistics),
                    rows =
                        listOf(
                            stringResource(Res.string.total_listening) to
                                pluralStringResource(
                                    Res.plurals.listening_times,
                                    listeningStats.totalListening,
                                    numberFormatter(listeningStats.totalListening),
                                ),
                            stringResource(Res.string.total_time_listening) to formatLongDuration(listeningStats.totalTimeMs),
                        ),
                )
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
                SongDetailsSection(
                    title = stringResource(Res.string.details),
                    rows = details,
                )
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
                SongDetailsSection(
                    title = stringResource(Res.string.information),
                    rows = information,
                )
            }
        }
    }
}

@Composable
private fun SongDetailsHeader(
    title: String,
    subtitle: String,
    thumbnail: String?,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            if (thumbnail != null) {
                AsyncImage(
                    url = thumbnail,
                    contentDescription = null,
                    modifier = Modifier.fillMaxWidth(),
                    contentScale = ContentScale.Crop,
                )
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.basicMarquee(),
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.basicMarquee(),
            )
        }
    }
}

@Composable
private fun SongDetailsSection(
    title: String,
    rows: List<Pair<String, String?>>,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(14.dp))
            rows.forEachIndexed { index, (label, value) ->
                if (index > 0) Spacer(modifier = Modifier.height(12.dp))
                SongDetailsRow(label = label, value = value)
            }
        }
    }
}

@Composable
private fun SongDetailsRow(
    label: String,
    value: String?,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium,
        )
        if (value == null) {
            ContainedLoadingIndicator(Modifier.size(24.dp))
        } else {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun detailValue(
    value: String?,
    loading: Boolean,
): String? =
    when {
        !value.isNullOrBlank() -> value
        loading -> null
        else -> stringResource(Res.string.unavailable)
    }

@Composable
private fun detailCount(
    value: Long?,
    loading: Boolean,
): String? = detailValue(value?.let(::formatDetailCount), loading)

private fun formatDetailCount(value: Long): String =
    DecimalFormat("#,###")
        .format(value)

@Composable
private fun streamSource(resource: PlaybackResource): String =
    when {
        resource.profileId == "cached-audio" -> stringResource(Res.string.cached_audio)
        resource.url.startsWith("file:") -> stringResource(Res.string.local_file)
        else -> stringResource(Res.string.youtube_music)
    }

@Composable
private fun formatLongDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return buildList {
        if (hours > 0L) add(pluralStringResource(Res.plurals.hours, hours.toInt(), hours))
        if (minutes > 0L) add(pluralStringResource(Res.plurals.minutes_short, minutes.toInt(), minutes))
        if (seconds > 0L || isEmpty()) add(pluralStringResource(Res.plurals.seconds_short, seconds.toInt(), seconds))
    }.joinToString(" ")
}
