package com.metrolist.android.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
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
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_like
import com.metrolist.shared.generated.resources.add_to_playlist
import com.metrolist.shared.generated.resources.added_to_named_playlist
import com.metrolist.shared.generated.resources.already_in_playlist_name
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.clear
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.could_not_add_to_playlist
import com.metrolist.shared.generated.resources.delete
import com.metrolist.shared.generated.resources.device_has_no_microphone
import com.metrolist.shared.generated.resources.error_unknown
import com.metrolist.shared.generated.resources.liked
import com.metrolist.shared.generated.resources.listening
import com.metrolist.shared.generated.resources.microphone_unavailable
import com.metrolist.shared.generated.resources.no_match_found
import com.metrolist.shared.generated.resources.no_matches
import com.metrolist.shared.generated.resources.no_recognized_songs_yet
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.play_on_app
import com.metrolist.shared.generated.resources.processing
import com.metrolist.shared.generated.resources.re_listen
import com.metrolist.shared.generated.resources.recognition
import com.metrolist.shared.generated.resources.recognition_error
import com.metrolist.shared.generated.resources.recognition_history
import com.metrolist.shared.generated.resources.search_recognized_songs
import com.metrolist.shared.generated.resources.tap_to_recognize
import com.metrolist.shared.generated.resources.try_again
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.recognition.RecognitionResult
import com.metrolist.shared.recognition.RecognitionStatus
import com.metrolist.shared.recognition.toSongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.LocalIsTv
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.tv.tvFocusHighlight
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RecognitionScreen(
    onNavigateBack: () -> Unit,
    onNavigateToHistory: () -> Unit,
) {
    val context = LocalContext.current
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
        title = stringResource(Res.string.recognition),
        onNavigateBack = onNavigateBack,
        actions = {
            IconButton(onClick = onNavigateToHistory) {
                Icon(
                    imageVector = MetrolistIcons.Outlined.History,
                    contentDescription = stringResource(Res.string.recognition_history),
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
                    .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            AnimatedContent(
                targetState = status,
                transitionSpec = {
                    (fadeIn() + scaleIn()).togetherWith(fadeOut() + scaleOut())
                },
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                label = "recognition_status",
            ) { current ->
                when (current) {
                    RecognitionStatus.Ready -> {
                        if (hasMicrophone) {
                            RecognitionReadyState(onStartRecognition = ::startRecognition)
                        } else {
                            RecognitionMessageState(
                                title = stringResource(Res.string.microphone_unavailable),
                                message = stringResource(Res.string.device_has_no_microphone),
                                icon = MetrolistIcons.Rounded.Mic,
                                onRetry = null,
                            )
                        }
                    }

                    RecognitionStatus.Listening -> {
                        RecognitionListeningState(
                            onCancel = { MusicRecognitionService.reset() },
                        )
                    }

                    RecognitionStatus.Processing -> {
                        RecognitionProcessingState()
                    }

                    is RecognitionStatus.NoMatch -> {
                        RecognitionNoMatchState(
                            message = current.message,
                            onTryAgain = ::startRecognition,
                        )
                    }

                    is RecognitionStatus.Error -> {
                        RecognitionErrorState(
                            message = current.message,
                            onTryAgain = ::startRecognition,
                        )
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
                        RecognitionSuccessState(
                            result = effectiveResult,
                            song = song,
                            isLiked = isLiked,
                            onPlay = { song?.let { playerConnection?.playSong(it, "") } },
                            onRetry = ::startRecognition,
                            onClose = { MusicRecognitionService.reset() },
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
                onChoosePlaylist = choosePlaylist@{ playlist ->

                    val message =
                        try {
                            when (withContext(Dispatchers.IO) { addSongToPlaylist(database, playlist, song) }) {
                                AddSongToPlaylistResult.InProgress -> {
                                    return@choosePlaylist
                                }

                                AddSongToPlaylistResult.Added -> {
                                    getString(Res.string.added_to_named_playlist, playlist.title)
                                }

                                AddSongToPlaylistResult.AlreadyPresent -> {
                                    getString(
                                        Res.string.already_in_playlist_name,
                                        playlist.title,
                                    )
                                }
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            getString(
                                Res.string.could_not_add_to_playlist,
                                playlist.title,
                                e.message ?: getString(Res.string.error_unknown),
                            )
                        }
                    Toast
                        .makeText(
                            context,
                            message,
                            Toast.LENGTH_SHORT,
                        ).show()

                    playlistSong = null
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
                        Text(stringResource(Res.string.search_recognized_songs))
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
                    contentDescription = stringResource(Res.string.clear),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        if (history.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(if (query.isBlank()) Res.string.no_recognized_songs_yet else Res.string.no_matches),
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
                                Icon(MetrolistIcons.Rounded.PlayArrow, contentDescription = stringResource(Res.string.play))
                            }
                            IconButton(onClick = { onDelete(entry) }) {
                                Icon(
                                    MetrolistIcons.Outlined.Delete,
                                    contentDescription = stringResource(Res.string.delete),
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
private fun RecognitionReadyState(onStartRecognition: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(200.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors =
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                    Color.Transparent,
                                ),
                        ),
                    ).clickable(onClick = onStartRecognition),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(160.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .tvFocusHighlight(CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = MetrolistIcons.Rounded.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }

        Text(
            text = stringResource(Res.string.tap_to_recognize),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun RecognitionListeningState(onCancel: () -> Unit) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val scale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.2f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(1000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
        label = "scale",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // Container large enough for scaled animation (200dp * 1.2 = 240dp)
        Box(
            modifier = Modifier.size(260.dp),
            contentAlignment = Alignment.Center,
        ) {
            // Outer pulsing ring
            Box(
                modifier =
                    Modifier
                        .size(200.dp)
                        .scale(scale)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
            )

            // Inner pulsing ring
            Box(
                modifier =
                    Modifier
                        .size(180.dp)
                        .scale(scale * 0.9f)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
            )

            // Main button
            Box(
                modifier =
                    Modifier
                        .size(160.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .tvFocusHighlight(CircleShape)
                        .clickable(onClick = onCancel),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = MetrolistIcons.Rounded.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }

        Text(
            text = stringResource(Res.string.listening),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )

        OutlinedButton(
            onClick = onCancel,
            modifier = Modifier.tvFocusHighlight(RoundedCornerShape(100.dp)),
        ) {
            Text(stringResource(Res.string.cancel))
        }
    }
}

@Composable
private fun RecognitionProcessingState() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        val infiniteTransition = rememberInfiniteTransition(label = "rotate")
        val rotation by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(2000, easing = LinearEasing),
                ),
            label = "rotation",
        )

        Box(
            modifier = Modifier.size(160.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(160.dp)
                        .clip(CircleShape)
                        .graphicsLayer { rotationZ = rotation }
                        .border(
                            width = 4.dp,
                            brush =
                                Brush.sweepGradient(
                                    colors =
                                        listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                            Color.Transparent,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                            MaterialTheme.colorScheme.primary,
                                        ),
                                ),
                            shape = CircleShape,
                        ),
            )

            Icon(
                imageVector = MetrolistIcons.Rounded.MusicNote,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        }

        Text(
            text = stringResource(Res.string.processing),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun RecognitionSuccessState(
    result: RecognitionResult,
    song: SongItem?,
    isLiked: Boolean,
    onRetry: () -> Unit,
    onPlay: () -> Unit,
    onClose: () -> Unit,
    onLike: () -> Unit,
    onAddToPlaylist: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.padding(horizontal = 16.dp),
    ) {
        // Album art
        Card(
            modifier =
                Modifier
                    .size(180.dp)
                    .aspectRatio(1f),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        ) {
            AsyncImage(
                model = result.coverArtHqUrl ?: result.coverArtUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Track info
        Text(
            text = result.title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Text(
            text = result.artist,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        result.album?.let { album ->
            Text(
                text = album,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Action buttons - stacked vertically
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Button(
                onClick = onPlay,
                enabled = song != null,
                modifier = Modifier.fillMaxWidth().tvFocusHighlight(RoundedCornerShape(100.dp)),
            ) {
                Icon(
                    imageVector = MetrolistIcons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(Res.string.play_on_app))
            }

            FilledTonalButton(
                onClick = onRetry,
                modifier = Modifier.fillMaxWidth().tvFocusHighlight(RoundedCornerShape(100.dp)),
            ) {
                Icon(
                    imageVector = MetrolistIcons.Rounded.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(Res.string.re_listen))
            }

            // Close button
            OutlinedButton(
                onClick = onClose,
                modifier = Modifier.fillMaxWidth().tvFocusHighlight(RoundedCornerShape(100.dp)),
            ) {
                Icon(
                    imageVector = MetrolistIcons.Outlined.Close,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(Res.string.close))
            }
        }

        if (song != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FilledTonalButton(
                    onClick = onLike,
                    modifier =
                        Modifier
                            .weight(1f)
                            .semantics {
                                selected = isLiked
                            }.tvFocusHighlight(RoundedCornerShape(100.dp)),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) {
                    Icon(
                        imageVector = if (isLiked) MetrolistIcons.Filled.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = stringResource(if (isLiked) Res.string.liked else Res.string.action_like),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                FilledTonalButton(
                    onClick = onAddToPlaylist,
                    modifier =
                        Modifier.weight(1f).tvFocusHighlight(RoundedCornerShape(100.dp)),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = stringResource(Res.string.add_to_playlist),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun RecognitionMessageState(
    title: String,
    message: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onRetry: (() -> Unit)?,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(120.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.errorContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.onErrorContainer,
            )
        }

        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )

        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 32.dp),
        )

        if (onRetry != null) {
            Button(
                onClick = onRetry,
                modifier = Modifier.tvFocusHighlight(RoundedCornerShape(100.dp)),
            ) {
                Icon(
                    imageVector = MetrolistIcons.Outlined.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(Res.string.try_again))
            }
        }
    }
}

@Composable
private fun RecognitionNoMatchState(
    message: String,
    onTryAgain: () -> Unit,
) {
    RecognitionMessageState(
        title = stringResource(Res.string.no_match_found),
        message = message,
        icon = MetrolistIcons.Outlined.Close,
        onRetry = onTryAgain,
    )
}

@Composable
private fun RecognitionErrorState(
    message: String,
    onTryAgain: () -> Unit,
) {
    RecognitionMessageState(
        title = stringResource(Res.string.recognition_error),
        message = message,
        icon = MetrolistIcons.Filled.Error,
        onRetry = onTryAgain,
    )
}
