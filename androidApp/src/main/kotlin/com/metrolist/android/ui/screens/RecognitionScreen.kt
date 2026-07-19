package com.metrolist.android.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.metrolist.android.recognition.MusicRecognitionService
import com.metrolist.android.LocalIsTv
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.ui.menu.PlaylistChooser
import com.metrolist.android.ui.tv.tvFocusHighlight
import com.metrolist.shared.recognition.RecognitionResult
import com.metrolist.shared.recognition.RecognitionStatus
import com.metrolist.shared.recognition.toSongItem
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.screens.settings.SettingsSubScreen
import com.metrolist.android.viewmodels.AddSongToPlaylistResult
import com.metrolist.android.viewmodels.addSongToPlaylist
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.RecognitionHistory
import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.koinInject
import kotlin.time.Clock

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RecognitionScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val database: MusicDatabase = koinInject()
    val playerConnection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()
    val isTv = LocalIsTv.current
    val hasMicrophone = remember(context) {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_MICROPHONE)
    }
    val status by MusicRecognitionService.status.collectAsState()
    var hasPermission by remember { mutableStateOf(MusicRecognitionService.hasRecordPermission(context)) }
    var showHistory by remember { mutableStateOf(false) }
    var historyQuery by remember { mutableStateOf("") }
    var confirmClearHistory by remember { mutableStateOf(false) }
    var playlistSong by remember { mutableStateOf<SongItem?>(null) }
    val editablePlaylists by database.dao().editablePlaylistsByCreateDateAsc().collectAsState(initial = emptyList())
    val recognitionHistory by remember(historyQuery) {
        if (historyQuery.isBlank()) database.dao().recognitionHistory() else database.dao().searchRecognitionHistory(historyQuery.trim())
    }.collectAsState(initial = emptyList())

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        if (granted) scope.launch { MusicRecognitionService.recognize(context) }
    }

    fun startRecognition() {
        if (!hasMicrophone) return
        if (hasPermission) {
            scope.launch { MusicRecognitionService.recognize(context) }
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(Unit) {
        if (!isTv && hasMicrophone && status is RecognitionStatus.Ready) startRecognition()
    }

    LaunchedEffect(status) {
        val result = (status as? RecognitionStatus.Success)?.result ?: return@LaunchedEffect
        scope.launch(Dispatchers.IO) {
            database.dao().insert(
                RecognitionHistory(
                    trackId = result.trackId.ifBlank { "${result.title}:${result.artist}" },
                    title = result.title,
                    artist = result.artist,
                    album = result.album,
                    coverArtUrl = result.coverArtUrl,
                    coverArtHqUrl = result.coverArtHqUrl,
                    genre = result.genre,
                    releaseDate = result.releaseDate,
                    label = result.label,
                    shazamUrl = result.shazamUrl,
                    appleMusicUrl = result.appleMusicUrl,
                    spotifyUrl = result.spotifyUrl,
                    isrc = result.isrc,
                    youtubeVideoId = result.youtubeVideoId,
                    recognizedAt = Clock.System.now().toLocalDateTime(TimeZone.UTC),
                ),
            )
        }
    }

    SettingsSubScreen(title = "Song recognition", onNavigateBack = onNavigateBack) {
        if (showHistory) {
            RecognitionHistoryContent(
                history = recognitionHistory,
                query = historyQuery,
                onQueryChange = { historyQuery = it },
                onClose = { showHistory = false },
                onPlay = { entry ->
                    entry.toSongItem()?.let { playerConnection?.playSong(it, "") }
                },
                onDelete = { entry -> scope.launch(Dispatchers.IO) { database.dao().deleteRecognitionHistoryById(entry.id) } },
                onClear = { confirmClearHistory = true },
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                TextButton(onClick = { showHistory = true }) { Text("Recognition history") }
                AnimatedContent(status, label = "recognition_status") { current ->
                    when (current) {
                        RecognitionStatus.Ready -> if (hasMicrophone) {
                            ReadyRecognition(::startRecognition)
                        } else {
                            MessageRecognition("Microphone unavailable", "This device does not provide a microphone.", null)
                        }
                        RecognitionStatus.Listening -> BusyRecognition("Listening", "Keep the microphone close to the music.")
                        RecognitionStatus.Processing -> BusyRecognition("Matching", "Generating a fingerprint and checking Shazam.")
                        is RecognitionStatus.NoMatch -> MessageRecognition("No match", current.message, ::startRecognition)
                        is RecognitionStatus.Error -> MessageRecognition("Recognition failed", current.message, ::startRecognition)
                        is RecognitionStatus.Success -> {
                            val song = current.result.toSongItem()
                            ResultRecognition(
                                result = current.result,
                                song = song,
                                isLiked = song?.let { SongLikeState.isLiked(it.id) } == true,
                                onRetry = ::startRecognition,
                                onPlay = { song?.let { playerConnection?.playSong(it, "") } },
                                onLike = { song?.let(SongLikeState::toggleLike) },
                                onAddToPlaylist = { playlistSong = song },
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text("Clear recognition history?") },
            text = { Text("All recognized songs will be removed from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearHistory = false
                    scope.launch(Dispatchers.IO) { database.dao().clearRecognitionHistory() }
                }) { Text("Clear", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmClearHistory = false }) { Text("Cancel") } },
        )
    }

    playlistSong?.let { song ->
        AdaptiveModalBottomSheet(onDismissRequest = { playlistSong = null }) {
            PlaylistChooser(
                playlists = editablePlaylists,
                onBack = { playlistSong = null },
                onChoosePlaylist = { playlist ->
                    playlistSong = null
                    scope.launch {
                        val message = try {
                            when (withContext(Dispatchers.IO) { addSongToPlaylist(database, playlist, song) }) {
                                AddSongToPlaylistResult.Added -> "Added to ${playlist.title}"
                                AddSongToPlaylistResult.AlreadyPresent -> "Already in ${playlist.title}"
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            "Couldn't add to ${playlist.title}: ${e.message ?: "Unknown error"}"
                        }
                        Toast.makeText(
                            context,
                            message,
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                },
            )
        }
    }
}

@Composable
private fun RecognitionHistoryContent(
    history: List<RecognitionHistory>,
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    onPlay: (RecognitionHistory) -> Unit,
    onDelete: (RecognitionHistory) -> Unit,
    onClear: () -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Recognition history", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = onClose) { Text("Recognize") }
            TextButton(onClick = onClear, enabled = history.isNotEmpty()) { Text("Clear") }
        }
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            label = { Text("Search recognized songs") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        if (history.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(if (query.isBlank()) "No recognized songs yet" else "No matches", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(history, key = RecognitionHistory::id) { entry ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            AsyncImage(
                                model = entry.coverArtHqUrl ?: entry.coverArtUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)),
                            )
                            Spacer(Modifier.size(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(entry.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(entry.artist, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(entry.recognizedAt.toString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { onPlay(entry) }, enabled = entry.toSongItem() != null) {
                                Icon(MetrolistIcons.Rounded.PlayArrow, contentDescription = "Play")
                            }
                            IconButton(onClick = { onDelete(entry) }) {
                                Icon(MetrolistIcons.Outlined.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadyRecognition(onStart: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Icon(MetrolistIcons.Outlined.Equalizer, null, modifier = Modifier.size(80.dp), tint = MaterialTheme.colorScheme.primary)
        Text("Recognize nearby music", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Metrolist records a short local sample, fingerprints it on-device, then sends only the fingerprint for matching.", textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = onStart, modifier = Modifier.tvFocusHighlight(RoundedCornerShape(100.dp))) { Text("Start listening") }
    }
}

@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun BusyRecognition(title: String, description: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        ContainedLoadingIndicator(modifier = Modifier.size(72.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(description, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MessageRecognition(title: String, message: String, onRetry: (() -> Unit)?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(message, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (onRetry != null) Button(onClick = onRetry, modifier = Modifier.tvFocusHighlight(RoundedCornerShape(100.dp))) { Text("Try again") }
    }
}

@Composable
private fun ResultRecognition(
    result: RecognitionResult,
    song: SongItem?,
    isLiked: Boolean,
    onRetry: () -> Unit,
    onPlay: () -> Unit,
    onLike: () -> Unit,
    onAddToPlaylist: () -> Unit,
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), shape = RoundedCornerShape(28.dp)) {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            AsyncImage(
                model = result.coverArtHqUrl ?: result.coverArtUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(180.dp).clip(RoundedCornerShape(24.dp)),
            )
            Spacer(Modifier.height(18.dp))
            Text(result.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(result.artist, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            result.album?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center) }
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onRetry, modifier = Modifier.weight(1f)) { Text("Again") }
                FilledTonalButton(onClick = onPlay, enabled = song != null, modifier = Modifier.weight(1f)) { Text("Play") }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilledTonalButton(onClick = onLike, enabled = song != null, modifier = Modifier.weight(0.8f)) {
                    Icon(
                        if (isLiked) MetrolistIcons.Filled.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
                        contentDescription = null,
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(if (isLiked) "Liked" else "Like")
                }
                FilledTonalButton(onClick = onAddToPlaylist, enabled = song != null, modifier = Modifier.weight(1.2f)) {
                    Icon(MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text("Add to playlist")
                }
            }
        }
    }
}
