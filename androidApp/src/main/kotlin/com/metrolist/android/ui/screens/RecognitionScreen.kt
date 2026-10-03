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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.metrolist.android.R
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.recognition.MusicRecognitionService
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.ui.menu.PlaylistChooser
import com.metrolist.android.ui.screens.settings.SettingsSubScreen
import com.metrolist.android.viewmodels.AddSongToPlaylistResult
import com.metrolist.android.viewmodels.addSongToPlaylist
import com.metrolist.android.viewmodels.createEditablePlaylist
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.RecognitionHistory
import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.recognition.RecognitionResult
import com.metrolist.shared.recognition.RecognitionStatus
import com.metrolist.shared.recognition.toSongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.LocalIsTv
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.tv.tvFocusHighlight
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RecognitionScreen(
    onNavigateBack: () -> Unit,
    onNavigateToHistory: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val database: MusicDatabase = koinInject()
    val playerConnection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()
    val isTv = LocalIsTv.current
    val hasMicrophone =
        remember(context) {
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_MICROPHONE)
        }
    val status by MusicRecognitionService.status.collectAsState()
    var hasPermission by remember { mutableStateOf(MusicRecognitionService.hasRecordPermission(context)) }
    var playlistSong by remember { mutableStateOf<SongItem?>(null) }
    val editablePlaylists by database.dao().editablePlaylistsByCreateDateAsc().collectAsState(initial = emptyList())
    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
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

    SettingsSubScreen(
        title = stringResource(R.string.recognition),
        onNavigateBack = onNavigateBack,
        actions = {
            IconButton(onClick = onNavigateToHistory) {
                Icon(
                    imageVector = MetrolistIcons.Outlined.History,
                    contentDescription = stringResource(R.string.recognition_history),
                )
            }
        },
        contentScrollable = false,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top,
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            AnimatedContent(
                targetState = status,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                label = "recognition_status",
            ) { current ->
                when (current) {
                    RecognitionStatus.Ready -> {
                        if (hasMicrophone) {
                            ReadyRecognition(::startRecognition)
                        } else {
                            MessageRecognition(
                                stringResource(R.string.microphone_unavailable),
                                stringResource(R.string.device_has_no_microphone),
                                null,
                            )
                        }
                    }

                    RecognitionStatus.Listening -> {
                        BusyRecognition(
                            stringResource(R.string.listening),
                            stringResource(R.string.keep_microphone_close),
                        )
                    }

                    RecognitionStatus.Processing -> {
                        BusyRecognition(
                            stringResource(R.string.matching),
                            stringResource(R.string.checking_shazam_fingerprint),
                        )
                    }

                    is RecognitionStatus.NoMatch -> {
                        MessageRecognition(stringResource(R.string.no_match), current.message, ::startRecognition)
                    }

                    is RecognitionStatus.Error -> {
                        MessageRecognition(stringResource(R.string.recognition_failed), current.message, ::startRecognition)
                    }

                    is RecognitionStatus.Success -> {
                        var resolvedVideoId by remember(current.result.trackId) {
                            mutableStateOf(current.result.youtubeVideoId)
                        }
                        LaunchedEffect(current.result.trackId) {
                            if (resolvedVideoId.isNullOrBlank()) {
                                val resolved = MusicRecognitionService.resolveYoutubeVideoId(current.result)
                                if (!resolved.isNullOrBlank()) {
                                    resolvedVideoId = resolved
                                    val trackId = current.result.trackId.ifBlank { "${current.result.title}:${current.result.artist}" }
                                    withContext(Dispatchers.IO) {
                                        database.dao().updateRecognitionHistoryVideoId(trackId, resolved)
                                    }
                                }
                            }
                        }
                        val effectiveResult =
                            remember(current.result, resolvedVideoId) {
                                if (resolvedVideoId != null && current.result.youtubeVideoId == null) {
                                    current.result.copy(youtubeVideoId = resolvedVideoId)
                                } else {
                                    current.result
                                }
                            }
                        val song = effectiveResult.toSongItem()
                        val isLiked = song != null && SongLikeState.isLiked(song.id)
                        ResultRecognition(
                            result = effectiveResult,
                            song = song,
                            isLiked = isLiked,
                            onRetry = ::startRecognition,
                            onPlay = { song?.let { playerConnection?.playSong(it, "") } },
                            onLike = {
                                song?.let { s ->
                                    val liked = SongLikeState.toggleLike(s)
                                    scope.launch(Dispatchers.IO) {
                                        val trackId =
                                            effectiveResult.trackId.ifBlank {
                                                "${effectiveResult.title}:${effectiveResult.artist}"
                                            }
                                        database.dao().updateRecognitionHistoryLikedByTrack(trackId, liked)
                                    }
                                }
                            },
                            onAddToPlaylist = { playlistSong = song },
                        )
                    }
                }
            }
        }
    }

    playlistSong?.let { song ->
        AdaptiveModalBottomSheet(onDismissRequest = { playlistSong = null }) {
            PlaylistChooser(
                playlists = editablePlaylists,
                onBack = { playlistSong = null },
                onCreatePlaylist =
                    if (GlobalYouTubeRepository.instance
                            .canManagePlaylists()
                    ) {
                        { name -> createEditablePlaylist(database, name) }
                    } else {
                        null
                    },
                onChoosePlaylist = { playlist ->
                    playlistSong = null
                    scope.launch {
                        val message =
                            try {
                                when (withContext(Dispatchers.IO) { addSongToPlaylist(database, playlist, song) }) {
                                    AddSongToPlaylistResult.InProgress -> {
                                        return@launch
                                    }

                                    AddSongToPlaylistResult.Added -> {
                                        resources.getString(R.string.added_to_named_playlist, playlist.title)
                                    }

                                    AddSongToPlaylistResult.AlreadyPresent -> {
                                        resources.getString(
                                            R.string.already_in_playlist_name,
                                            playlist.title,
                                        )
                                    }
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                resources.getString(
                                    R.string.could_not_add_to_playlist,
                                    playlist.title,
                                    e.message ?: resources.getString(R.string.error_unknown),
                                )
                            }
                        Toast
                            .makeText(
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecognitionHistoryContent(
    history: List<RecognitionHistory>,
    query: String,
    onQueryChange: (String) -> Unit,
    onPlay: (RecognitionHistory) -> Unit,
    onDelete: (RecognitionHistory) -> Unit,
    onClear: () -> Unit,
) {
    val textFieldState = rememberTextFieldState(initialText = query)
    val latestQuery by rememberUpdatedState(query)
    val latestOnQueryChange by rememberUpdatedState(onQueryChange)

    LaunchedEffect(query) {
        if (textFieldState.text.toString() != query) {
            textFieldState.setTextAndPlaceCursorAtEnd(query)
        }
    }

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .collect { text ->
                if (text != latestQuery) {
                    latestOnQueryChange(text)
                }
            }
    }

    val searchBarColors =
        SearchBarDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                modifier = Modifier.weight(1f).height(56.dp),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 0.dp,
            ) {
                SearchBarDefaults.InputField(
                    state = textFieldState,
                    onSearch = {},
                    expanded = false,
                    onExpandedChange = {},
                    modifier = Modifier.fillMaxSize(),
                    placeholder = {
                        Text(stringResource(R.string.search_recognized_songs))
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = MetrolistIcons.Default.Search,
                            contentDescription = null,
                        )
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(
                                    imageVector = MetrolistIcons.Default.Clear,
                                    contentDescription = null,
                                )
                            }
                        }
                    },
                    colors = searchBarColors.inputFieldColors,
                )
            }
            Spacer(Modifier.size(8.dp))
            FilledTonalIconButton(
                onClick = onClear,
                enabled = history.isNotEmpty(),
                modifier = Modifier.size(56.dp),
                colors =
                    IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
            ) {
                Icon(
                    imageVector = MetrolistIcons.Outlined.Delete,
                    contentDescription = stringResource(R.string.clear),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        if (history.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(if (query.isBlank()) R.string.no_recognized_songs_yet else R.string.no_matches),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
                                Text(
                                    entry.artist,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    entry.recognizedAt.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { onPlay(entry) }, enabled = entry.toSongItem() != null) {
                                Icon(MetrolistIcons.Rounded.PlayArrow, contentDescription = stringResource(R.string.play))
                            }
                            IconButton(onClick = { onDelete(entry) }) {
                                Icon(
                                    MetrolistIcons.Outlined.Delete,
                                    contentDescription = stringResource(R.string.delete),
                                    tint = MaterialTheme.colorScheme.error,
                                )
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
        Text(stringResource(R.string.recognize_nearby_music), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            stringResource(R.string.recognition_privacy_description),
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onStart, modifier = Modifier.tvFocusHighlight(RoundedCornerShape(100.dp))) {
            Text(stringResource(R.string.start_listening))
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun BusyRecognition(
    title: String,
    description: String,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        ContainedLoadingIndicator(modifier = Modifier.size(72.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(description, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MessageRecognition(
    title: String,
    message: String,
    onRetry: (() -> Unit)?,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(message, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (onRetry !=
            null
        ) {
            Button(
                onClick = onRetry,
                modifier = Modifier.tvFocusHighlight(RoundedCornerShape(100.dp)),
            ) { Text(stringResource(R.string.updates_retry)) }
        }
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
    val useStackedActions = LocalConfiguration.current.fontScale >= 1.3f
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), shape = RoundedCornerShape(28.dp)) {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            AsyncImage(
                model = result.coverArtHqUrl ?: result.coverArtUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(180.dp).clip(RoundedCornerShape(24.dp)),
            )
            Spacer(Modifier.height(18.dp))
            Text(
                result.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                result.artist,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            result.album?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(20.dp))
            if (useStackedActions) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.again)) }
                    FilledTonalButton(
                        onClick = onPlay,
                        enabled = song != null,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.play)) }
                }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = onRetry, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.again)) }
                    FilledTonalButton(
                        onClick = onPlay,
                        enabled = song != null,
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.play)) }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (useStackedActions) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    FilledTonalButton(
                        onClick = onLike,
                        enabled = song != null,
                        modifier =
                            Modifier.fillMaxWidth().semantics {
                                selected = isLiked
                            },
                    ) {
                        Icon(
                            if (isLiked) MetrolistIcons.Filled.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
                            contentDescription = null,
                        )
                        Spacer(Modifier.size(8.dp))
                        Text(
                            text = stringResource(if (isLiked) R.string.liked else R.string.action_like),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    FilledTonalButton(
                        onClick = onAddToPlaylist,
                        enabled = song != null,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd, contentDescription = null)
                        Spacer(Modifier.size(8.dp))
                        Text(
                            text = stringResource(R.string.add_to_playlist),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FilledTonalButton(
                        onClick = onLike,
                        enabled = song != null,
                        modifier =
                            Modifier.weight(1f).semantics {
                                selected = isLiked
                            },
                        contentPadding = PaddingValues(horizontal = 12.dp),
                    ) {
                        Icon(
                            if (isLiked) MetrolistIcons.Filled.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
                            contentDescription = null,
                        )
                        Spacer(Modifier.size(8.dp))
                        Text(
                            text = stringResource(if (isLiked) R.string.liked else R.string.action_like),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    FilledTonalButton(
                        onClick = onAddToPlaylist,
                        enabled = song != null,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                    ) {
                        Icon(MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd, contentDescription = null)
                        Spacer(Modifier.size(8.dp))
                        Text(
                            text = stringResource(R.string.add_to_playlist),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
