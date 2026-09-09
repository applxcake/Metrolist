/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.menu

import android.content.Intent
import android.media.audiofx.AudioEffect
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalListenTogetherManager
import com.metrolist.android.R
import com.metrolist.android.deviceconnect.AndroidDeviceConnect
import com.metrolist.android.listentogether.AndroidListenTogetherManager
import com.metrolist.android.playback.AudioCacheManager
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.playback.SongDownloadManager
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.ui.component.Material3MenuGroup
import com.metrolist.android.ui.component.Material3MenuItemData
import com.metrolist.android.ui.download.rememberDownloadPermissionGate
import com.metrolist.android.viewmodels.AddSongToPlaylistResult
import com.metrolist.android.viewmodels.PlayerViewModel
import com.metrolist.android.viewmodels.addSongToPlaylist
import com.metrolist.android.viewmodels.createEditablePlaylist
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.KIND_DOWNLOAD
import com.metrolist.shared.db.entities.Playlist
import com.metrolist.shared.deviceconnect.DcRoomRole
import com.metrolist.shared.listentogether.ListenTogetherRoomRole
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.canToggleMusicVideo
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.settings.MusicVideoQuality
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.targetHeight
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.ui.components.PlayerMenuActionGroup
import com.metrolist.shared.ui.components.PlayerMenuPrimaryActions
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.ExpressiveMediaMenuHeader
import com.metrolist.shared.ui.menu.MediaMenuHeaderAction
import com.metrolist.shared.ui.theme.ComponentShapes
import com.metrolist.shared.utils.formatPlaybackSpeed
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlayerMenu(
    playerViewModel: PlayerViewModel,
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    playbackSpeed: Float,
    onPlaybackSpeedChange: (Float) -> Unit,
    onDismiss: () -> Unit,
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToListenTogether: () -> Unit = {},
    onShowSongDetails: () -> Unit = onDismiss,
) {
    val uiState by playerViewModel.uiState.collectAsState()
    val currentSong = uiState.currentSong
    val songTitle = currentSong?.title ?: stringResource(R.string.unknown)
    val artistName = currentSong?.artists?.joinToString(", ") { it.name } ?: stringResource(R.string.unknown_artist)
    val thumbnail = currentSong?.displayThumbnail
    val firstArtistId = currentSong?.artists?.firstOrNull()?.id
    val context = LocalContext.current
    val resources = LocalResources.current
    val coroutineScope = rememberCoroutineScope()
    val database: MusicDatabase = koinInject()
    val downloadManager: SongDownloadManager = koinInject()
    val audioCacheManager: AudioCacheManager = koinInject()
    val requireDownloadNotifications = rememberDownloadPermissionGate()
    val listenTogetherManager = LocalListenTogetherManager.current
    val listenTogetherRole by listenTogetherManager?.role?.collectAsState()
        ?: remember { mutableStateOf(ListenTogetherRoomRole.NONE) }
    val isInListenTogetherRoom by listenTogetherManager?.isInRoom?.collectAsState()
        ?: remember { mutableStateOf(false) }

    val deviceConnectState by AndroidDeviceConnect.manager.playbackSync.state
        .collectAsState()
    val isGuest =
        (isInListenTogetherRoom && listenTogetherRole == ListenTogetherRoomRole.GUEST) ||
            (deviceConnectState.sessionId != null && deviceConnectState.roomRole == DcRoomRole.GUEST)

    val playerConnection = LocalPlayerConnection.current
    val currentPlaybackResource by playerConnection?.currentPlaybackResource?.collectAsState() ?: remember { mutableStateOf(null) }

    val editablePlaylists = rememberEditablePlaylists(database)

    var showPlaylistChooser by remember { mutableStateOf(false) }
    var showPlaybackSpeed by remember { mutableStateOf(false) }
    var showVideoResolution by remember { mutableStateOf(false) }
    var downloadRefreshKey by remember { mutableIntStateOf(0) }
    var isDownloaded by remember(currentSong?.id) { mutableStateOf(false) }
    val isDisliked = currentSong?.id?.let { SongLikeState.isDisliked(it) } ?: false
    var containingPlaylistName by remember(currentSong?.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(isInListenTogetherRoom) {
        if (isInListenTogetherRoom) showPlaybackSpeed = false
    }

    LaunchedEffect(currentSong?.id, downloadRefreshKey) {
        val songId = currentSong?.id
        isDownloaded =
            if (songId == null) {
                false
            } else {
                withContext(Dispatchers.IO) { database.dao().cachedAudio(songId)?.kind == KIND_DOWNLOAD }
            }
    }

    LaunchedEffect(currentSong?.id, editablePlaylists) {
        val songId = currentSong?.id
        containingPlaylistName =
            if (songId == null) {
                null
            } else {
                withContext(Dispatchers.IO) {
                    val playlistIds =
                        database
                            .dao()
                            .playlistSongMaps(songId)
                            .map { it.playlistId }
                            .toSet()
                    editablePlaylists.firstOrNull { it.id in playlistIds }?.title
                }
            }
    }

    AdaptiveModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = ComponentShapes.BottomSheetShape,
    ) {
        if (showPlaylistChooser) {
            PlaylistChooser(
                playlists = editablePlaylists,
                onBack = { showPlaylistChooser = false },
                onCreatePlaylist =
                    if (GlobalYouTubeRepository.instance
                            .canManagePlaylists()
                    ) {
                        { name -> createEditablePlaylist(database, name) }
                    } else {
                        null
                    },
                onChoosePlaylist = { playlist ->
                    val song = currentSong?.toSongItem()
                    if (song != null) {
                        coroutineScope.launch {
                            val message =
                                try {
                                    when (withContext(Dispatchers.IO) { addSongToPlaylist(database, playlist, song) }) {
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
                            onDismiss()
                        }
                    }
                },
            )
        } else if (showVideoResolution) {
            VideoResolutionPage(
                currentHeight = currentPlaybackResource?.videoHeight,
                availableHeights = currentPlaybackResource?.availableVideoHeights.orEmpty(),
                selectedQuality = Settings.shared.musicVideoQuality,
                onSelect = { quality ->
                    playerViewModel.changeMusicVideoResolution(quality)
                    showVideoResolution = false
                    onDismiss()
                },
                onBack = { showVideoResolution = false },
            )
        } else if (showPlaybackSpeed) {
            PlaybackSpeedPage(
                speed = playbackSpeed,
                onSpeedChange = onPlaybackSpeedChange,
                onBack = { showPlaybackSpeed = false },
            )
        } else {
            LazyColumn(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding =
                    PaddingValues(
                        bottom = 8.dp + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding(),
                    ),
            ) {
                // Header: Title, Artist, Thumbnail, Like, Play/Pause
                item {
                    ExpressiveMediaMenuHeader(
                        title = songTitle,
                        subtitle = artistName,
                        thumbnail = thumbnail,
                        actions =
                            listOf(
                                MediaMenuHeaderAction(
                                    icon = if (uiState.isLiked) MetrolistIcons.Filled.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
                                    contentDescription = stringResource(if (uiState.isLiked) R.string.unlike else R.string.action_like),
                                    onClick = { playerViewModel.toggleLike() },
                                    isToggle = true,
                                    isChecked = uiState.isLiked,
                                ),
                                MediaMenuHeaderAction(
                                    icon = if (uiState.isPlaying) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                                    contentDescription = stringResource(if (uiState.isPlaying) R.string.pause else R.string.play),
                                    onClick = playerViewModel::togglePlayPause,
                                    isPrimary = true,
                                ),
                            ),
                    )
                }

                // Volume Section
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp),
                        colors =
                            CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            ),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.volume),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Slider(
                                    value = volume,
                                    onValueChange = onVolumeChange,
                                    modifier = Modifier.weight(1f),
                                    colors =
                                        SliderDefaults.colors(
                                            thumbColor = MaterialTheme.colorScheme.primary,
                                            activeTrackColor = MaterialTheme.colorScheme.primary,
                                            inactiveTrackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                                        ),
                                )

                                Icon(
                                    imageVector = MetrolistIcons.Default.MusicNote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Action row: Start Radio, Add to Playlist, Share
                item {
                    PlayerMenuPrimaryActions(
                        actions =
                            listOfNotNull(
                                currentSong
                                    ?.takeUnless {
                                        isGuest
                                    }?.let { song ->
                                        PlayerMenuAction(MetrolistIcons.Outlined.Sensors, stringResource(R.string.start_radio), onClick = {
                                            playerViewModel.startRadio(song.toSongItem())
                                            onDismiss()
                                        })
                                    },
                                PlayerMenuAction(
                                    MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd,
                                    stringResource(R.string.add_to_playlist),
                                ) {
                                    showPlaylistChooser = true
                                },
                                PlayerMenuAction(MetrolistIcons.Outlined.Share, stringResource(R.string.share)) {
                                    playerViewModel.shareSong()
                                    onDismiss()
                                },
                            ),
                    )
                }

                if (isGuest) {
                    item {
                        PlayerMenuActionGroup(
                            actions =
                                listOf(
                                    PlayerMenuAction(
                                        icon = MetrolistIcons.AutoMirrored.Outlined.QueueMusic,
                                        title = stringResource(R.string.suggest_to_host),
                                        onClick = {
                                            currentSong?.toSongItem()?.let { AndroidListenTogetherManager.suggestTrack(it) }
                                            Toast
                                                .makeText(
                                                    context,
                                                    resources.getString(R.string.suggested_to_host),
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                            onDismiss()
                                        },
                                    ),
                                ),
                        )
                    }
                }

                // View Artist, View Album, Song Details
                item {
                    PlayerMenuActionGroup(
                        actions =
                            buildList {
                                currentSong?.artists?.forEach { artist ->
                                    artist.id?.let { artistId ->
                                        add(
                                            PlayerMenuAction(
                                                icon = MetrolistIcons.Outlined.Person,
                                                title = stringResource(R.string.view_artist),
                                                description = artist.name,
                                                onClick = {
                                                    onNavigateToArtist(artistId)
                                                    onDismiss()
                                                },
                                            ),
                                        )
                                    }
                                }
                                currentSong?.albumId?.let { albumId ->
                                    add(
                                        PlayerMenuAction(
                                            icon = MetrolistIcons.Outlined.Album,
                                            title = stringResource(R.string.view_album),
                                            description = currentSong.album?.takeIf { it.isNotBlank() },
                                            onClick = {
                                                onNavigateToAlbum(albumId)
                                                onDismiss()
                                            },
                                        ),
                                    )
                                }
                                add(
                                    PlayerMenuAction(
                                        icon = MetrolistIcons.Outlined.Info,
                                        title = stringResource(R.string.song_details),
                                        onClick = onShowSongDetails,
                                    ),
                                )
                            },
                    )
                }

                // Music video toggle: swap the current track for its official music video or vice versa.
                // Hidden in Listen Together rooms, since swapping the host's queue item would
                // desync the shared playback for every participant.
                val currentSongItem = currentSong?.toSongItem()
                val isCurrentlyVideo = uiState.isVideoModeActive
                val canToggle = currentSongItem?.canToggleMusicVideo == true
                val videoModeAvailable =
                    !isInListenTogetherRoom &&
                        canToggle &&
                        (isCurrentlyVideo || Settings.shared.enableMusicVideos)
                if (videoModeAvailable) {
                    item {
                        PlayerMenuActionGroup(
                            actions =
                                listOf(
                                    PlayerMenuAction(
                                        icon =
                                            if (isCurrentlyVideo) {
                                                MetrolistIcons.Outlined.MusicNote
                                            } else {
                                                MetrolistIcons.Outlined.PlayArrow
                                            },
                                        title =
                                            when {
                                                uiState.isVideoModeResolving -> {
                                                    stringResource(R.string.music_video_looking_up)
                                                }

                                                isCurrentlyVideo -> {
                                                    stringResource(R.string.play_original_track)
                                                }

                                                else -> {
                                                    stringResource(R.string.play_music_video)
                                                }
                                            },
                                        enabled = !uiState.isVideoModeResolving,
                                        onClick = {
                                            onDismiss()
                                            playerViewModel.toggleVideoMode()
                                        },
                                    ),
                                ),
                        )
                    }
                }

                if (isCurrentlyVideo && !isInListenTogetherRoom) {
                    item {
                        PlayerMenuActionGroup(
                            actions =
                                listOf(
                                    PlayerMenuAction(
                                        icon = MetrolistIcons.Outlined.Tune,
                                        title = stringResource(R.string.music_video_resolution),
                                        description = stringResource(R.string.music_video_resolution_desc),
                                        onClick = { showVideoResolution = true },
                                    ),
                                ),
                        )
                    }
                }

                // Library/Remove Library, Download/Remove Download
                item {
                    PlayerMenuActionGroup(
                        actions =
                            buildList {
                                add(
                                    PlayerMenuAction(
                                        icon = MetrolistIcons.Outlined.LibraryAdd,
                                        title = stringResource(R.string.remove_from_library),
                                        onClick = {
                                            // Handle remove from library logic if available
                                            onDismiss()
                                        },
                                    ),
                                )
                                add(
                                    PlayerMenuAction(
                                        icon =
                                            if (isDownloaded) {
                                                MetrolistIcons.Outlined.LibraryAddCheck
                                            } else {
                                                MetrolistIcons.Outlined.Download
                                            },
                                        title = stringResource(if (isDownloaded) R.string.remove_download else R.string.action_download),
                                        onClick = {
                                            val song = currentSong?.toSongItem()
                                            if (song != null) {
                                                if (isDownloaded) {
                                                    coroutineScope.launch {
                                                        val removed = audioCacheManager.removeDownload(song.id)
                                                        Toast
                                                            .makeText(
                                                                context,
                                                                resources.getString(
                                                                    if (removed) R.string.removed_download else R.string.download_not_found,
                                                                ),
                                                                Toast.LENGTH_SHORT,
                                                            ).show()
                                                        downloadRefreshKey++
                                                        onDismiss()
                                                    }
                                                } else {
                                                    requireDownloadNotifications {
                                                        coroutineScope.launch {
                                                            val ok = downloadManager.download(song)
                                                            Toast
                                                                .makeText(
                                                                    context,
                                                                    if (ok) {
                                                                        resources.getString(
                                                                            R.string.queued_song,
                                                                            song.title,
                                                                        )
                                                                    } else {
                                                                        resources.getString(R.string.could_not_queue_download)
                                                                    },
                                                                    Toast.LENGTH_SHORT,
                                                                ).show()
                                                            if (ok) downloadRefreshKey++
                                                        }
                                                    }
                                                    onDismiss()
                                                }
                                            }
                                        },
                                    ),
                                )
                                add(
                                    PlayerMenuAction(
                                        icon = if (isDisliked) MetrolistIcons.Filled.ThumbDown else MetrolistIcons.Outlined.ThumbDown,
                                        title = stringResource(if (isDisliked) R.string.remove_dislike else R.string.dislike_song),
                                        onClick = {
                                            playerViewModel.toggleDislikeCurrentSong()
                                            Toast
                                                .makeText(
                                                    context,
                                                    resources.getString(
                                                        if (isDisliked) R.string.removed_dislike else R.string.disliked_song,
                                                    ),
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                            onDismiss()
                                        },
                                    ),
                                )
                                if (firstArtistId != null) {
                                    add(
                                        PlayerMenuAction(
                                            icon = MetrolistIcons.Outlined.Block,
                                            title = stringResource(R.string.block_artist),
                                            description = artistName,
                                            onClick = {
                                                playerViewModel.blockCurrentArtist()
                                                Toast
                                                    .makeText(
                                                        context,
                                                        resources.getQuantityString(R.plurals.blocked_artists_count, 1, 1),
                                                        Toast.LENGTH_SHORT,
                                                    ).show()
                                                onDismiss()
                                            },
                                        ),
                                    )
                                }
                            },
                    )
                }

                item {
                    PlayerMenuActionGroup(
                        actions =
                            listOf(
                                PlayerMenuAction(
                                    icon = MetrolistIcons.Default.Groups,
                                    title = stringResource(R.string.listen_together),
                                    onClick = {
                                        onDismiss()
                                        onNavigateToListenTogether()
                                    },
                                ),
                            ),
                    )
                }

                item {
                    PlayerMenuActionGroup(
                        actions =
                            listOfNotNull(
                                PlayerMenuAction(
                                    icon = MetrolistIcons.Outlined.BarChart,
                                    title = stringResource(R.string.equalizer),
                                    description = stringResource(R.string.adjust_audio_equalizer),
                                    onClick = {
                                        val audioSessionId = playerConnection?.audioSessionId ?: 0
                                        if (audioSessionId <= 0) {
                                            Toast.makeText(context, R.string.equalizer_not_found, Toast.LENGTH_SHORT).show()
                                        } else {
                                            val intent =
                                                Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
                                                    putExtra(AudioEffect.EXTRA_AUDIO_SESSION, audioSessionId)
                                                    putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                                                    putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
                                                }
                                            if (intent.resolveActivity(context.packageManager) != null) {
                                                context.startActivity(intent)
                                            } else {
                                                Toast.makeText(context, R.string.equalizer_not_found, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                        onDismiss()
                                    },
                                ),
                                PlayerMenuAction(
                                    icon = MetrolistIcons.Outlined.Tune,
                                    title = stringResource(R.string.playback_speed_action),
                                    description = stringResource(R.string.playback_speed_description),
                                    onClick = { showPlaybackSpeed = true },
                                ).takeUnless { isInListenTogetherRoom },
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaybackSpeedPage(
    speed: Float,
    onSpeedChange: (Float) -> Unit,
    onBack: () -> Unit,
) {
    val speedDescription = stringResource(R.string.playback_speed_value, formatPlaybackSpeed(speed))
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.playback_speed),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            TextButton(onClick = onBack) {
                Text(stringResource(R.string.done))
            }
        }

        Slider(
            value = speed,
            onValueChange = onSpeedChange,
            valueRange = 0.5f..2.0f,
            steps = 29,
            modifier = Modifier.fillMaxWidth().semantics { stateDescription = speedDescription },
        )
    }
}

@Composable
private fun VideoResolutionPage(
    currentHeight: Int?,
    availableHeights: List<Int>,
    selectedQuality: MusicVideoQuality,
    onSelect: (MusicVideoQuality) -> Unit,
    onBack: () -> Unit,
) {
    val selectableQualities =
        MusicVideoQuality.entries.filter { quality ->
            quality.targetHeight == null ||
                quality.targetHeight in availableHeights ||
                quality.targetHeight == currentHeight
        }
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onBack) { Text(stringResource(R.string.back)) }
                Text(
                    text = stringResource(R.string.music_video_resolution),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
        item {
            PlayerMenuActionGroup(
                actions =
                    selectableQualities.map { quality ->
                        PlayerMenuAction(
                            icon = MetrolistIcons.Outlined.Tune,
                            title = quality.displayName(),
                            description =
                                if (
                                    quality == selectedQuality ||
                                    (quality.targetHeight != null && quality.targetHeight == currentHeight)
                                ) {
                                    stringResource(R.string.music_video_resolution_current)
                                } else {
                                    null
                                },
                            onClick = { onSelect(quality) },
                        )
                    },
            )
        }
    }
}

@Composable
private fun MusicVideoQuality.displayName(): String =
    when (this) {
        MusicVideoQuality.AUTO -> stringResource(R.string.music_video_quality_auto)
        MusicVideoQuality.P2160 -> "4K (2160p)"
        else -> stringResource(R.string.music_video_quality_resolution, name.drop(1))
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaylistChooser(
    playlists: List<Playlist>,
    onBack: () -> Unit,
    onChoosePlaylist: (Playlist) -> Unit,
    modifier: Modifier = Modifier,
    onCreatePlaylist: (suspend (String) -> Result<Playlist>)? = null,
) {
    val scope = rememberCoroutineScope()
    var showCreateDialog by remember { mutableStateOf(false) }
    var playlistName by remember { mutableStateOf("") }

    if (showCreateDialog && onCreatePlaylist != null) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(stringResource(R.string.create_playlist)) },
            text = {
                OutlinedTextField(
                    value = playlistName,
                    onValueChange = { playlistName = it },
                    label = { Text(stringResource(R.string.playlist_name)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = playlistName.isNotBlank(),
                    onClick = {
                        val name = playlistName
                        showCreateDialog = false
                        playlistName = ""
                        scope.launch {
                            onCreatePlaylist(name)
                                .onSuccess(onChoosePlaylist)
                        }
                    },
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 16.dp + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()),
    ) {
        item {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.add_to_playlist),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                TextButton(onClick = onBack) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }

        if (onCreatePlaylist != null) {
            item {
                Material3MenuGroup(
                    items =
                        listOf(
                            Material3MenuItemData(
                                title = { Text(stringResource(R.string.create_playlist)) },
                                icon = { Icon(imageVector = MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd, contentDescription = null) },
                                onClick = { showCreateDialog = true },
                            ),
                        ),
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
            Material3MenuGroup(
                items =
                    playlists.map { playlist ->
                        Material3MenuItemData(
                            icon = {
                                Icon(
                                    imageVector = MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd,
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp),
                                )
                            },
                            title = { Text(playlist.title) },
                            description = { Text(pluralStringResource(R.plurals.song_count, playlist.songCount, playlist.songCount)) },
                            onClick = { onChoosePlaylist(playlist) },
                        )
                    },
            )
        }
    }
}

private fun PlayerViewModel.SongUiModel.toSongItem(): SongItem =
    SongItem(
        id = id,
        title = title,
        thumbnail = thumbnail,
        artists = artists,
        album = album?.let { AlbumTiny(id = albumId, name = it) },
        duration = duration?.div(1000L),
        isExplicit = isExplicit,
        isUploaded = isUploaded,
        musicVideoType = musicVideoType,
        explicitness = explicitness,
    )
