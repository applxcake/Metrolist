package com.metrolist.shared.ui.mobile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.album
import com.metrolist.shared.generated.resources.artist
import com.metrolist.shared.generated.resources.bitrate
import com.metrolist.shared.generated.resources.bitrate_value
import com.metrolist.shared.generated.resources.cached_audio
import com.metrolist.shared.generated.resources.client
import com.metrolist.shared.generated.resources.codecs
import com.metrolist.shared.generated.resources.details
import com.metrolist.shared.generated.resources.duration
import com.metrolist.shared.generated.resources.file_size
import com.metrolist.shared.generated.resources.itag
import com.metrolist.shared.generated.resources.local_file
import com.metrolist.shared.generated.resources.loudness
import com.metrolist.shared.generated.resources.loudness_value
import com.metrolist.shared.generated.resources.media_id
import com.metrolist.shared.generated.resources.mime_type
import com.metrolist.shared.generated.resources.no_song_selected
import com.metrolist.shared.generated.resources.profile
import com.metrolist.shared.generated.resources.sample_rate
import com.metrolist.shared.generated.resources.sample_rate_value
import com.metrolist.shared.generated.resources.source
import com.metrolist.shared.generated.resources.title
import com.metrolist.shared.generated.resources.youtube_music
import com.metrolist.shared.ui.components.ModalBottomSheet
import com.metrolist.shared.ui.playback.PlaybackUiState
import com.metrolist.shared.ui.theme.ComponentShapes
import com.metrolist.shared.ui.utils.rememberFileSizeFormatter
import com.metrolist.shared.utils.formatDuration
import com.metrolist.shared.utils.formatLoudness
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MobileSongDetailsSheet(
    state: PlaybackUiState,
    database: MusicDatabase,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, shape = ComponentShapes.BottomSheetShape) {
        val song = state.currentSong
        if (song == null) {
            Text(stringResource(Res.string.no_song_selected), modifier = Modifier.padding(24.dp))
            return@ModalBottomSheet
        }
        val storedSong by remember(database, song.id) { database.dao().song(song.id) }.collectAsState(initial = null)
        val format = storedSong?.takeIf { it.song.id == song.id }?.format
        val resource = state.currentPlaybackResource
        val fileSize = rememberFileSizeFormatter()
        val rows =
            buildList {
                add(stringResource(Res.string.title) to song.title)
                add(stringResource(Res.string.artist) to song.artists.joinToString { it.name })
                song.album?.name?.let { add(stringResource(Res.string.album) to it) }
                add(stringResource(Res.string.media_id) to song.id)
                state.durationMs.takeIf { it > 0 }?.let { add(stringResource(Res.string.duration) to formatDuration(it)) }
                add(
                    stringResource(Res.string.source) to
                        stringResource(
                            when {
                                song.isLocal -> Res.string.local_file
                                resource?.profileId == "cached-audio" -> Res.string.cached_audio
                                else -> Res.string.youtube_music
                            },
                        ),
                )
                resource?.clientName?.takeIf { it.isNotBlank() && it != "unknown" }?.let {
                    add(stringResource(Res.string.client) to it)
                }
                resource?.profileId?.takeIf { it.isNotBlank() && it != "unknown" }?.let {
                    add(stringResource(Res.string.profile) to it)
                }
                (resource?.itag ?: format?.itag)?.let { add(stringResource(Res.string.itag) to it.toString()) }
                (resource?.mimeType ?: format?.mimeType)?.let { add(stringResource(Res.string.mime_type) to it) }
                (resource?.codecs ?: format?.codecs)?.let { add(stringResource(Res.string.codecs) to it) }
                (resource?.bitrate ?: format?.bitrate)?.takeIf { it > 0 }?.let {
                    add(stringResource(Res.string.bitrate) to stringResource(Res.string.bitrate_value, it / 1000))
                }
                (resource?.sampleRate ?: format?.sampleRate)?.takeIf { it > 0 }?.let {
                    add(stringResource(Res.string.sample_rate) to stringResource(Res.string.sample_rate_value, it))
                }
                (resource?.loudnessDb ?: format?.loudnessDb)?.let {
                    add(stringResource(Res.string.loudness) to stringResource(Res.string.loudness_value, formatLoudness(it)))
                }
                (resource?.contentLengthBytes ?: format?.contentLength)?.takeIf { it > 0 }?.let {
                    add(stringResource(Res.string.file_size) to fileSize(it))
                }
            }
        SelectionContainer {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(stringResource(Res.string.details), style = MaterialTheme.typography.titleLarge)
                rows.forEach { (label, value) ->
                    Column {
                        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(value, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}
