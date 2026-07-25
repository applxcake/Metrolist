/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.menu

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalListenTogetherManager
import com.metrolist.android.R
import com.metrolist.android.listentogether.AndroidListenTogetherManager
import com.metrolist.android.playback.AudioCacheManager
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
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.ui.components.PlayerMenuActionGroup
import com.metrolist.shared.ui.components.PlayerMenuPrimaryActions
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.theme.ComponentShapes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import kotlin.math.roundToInt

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
    onShowSongDetails: () -> Unit = onDismiss,
) {
    val uiState by playerViewModel.uiState.collectAsState()
    val currentSong = uiState.currentSong
    val songTitle = currentSong?.title ?: stringResource(R.string.unknown)
    val artistName = currentSong?.artists?.joinToString(", ") { it.name } ?: stringResource(R.string.unknown_artist)
    val thumbnail = currentSong?.displayThumbnail
    val firstArtistId = currentSong?.artists?.firstOrNull()?.id
    val isDisliked = currentSong?.id?.let(SongLikeState::isDisliked) == true
    val context = LocalContext.current
    val resources = LocalResources.current
    val coroutineScope = rememberCoroutineScope()
    val database: MusicDatabase = koinInject()
    val downloadManager: SongDownloadManager = koinInject()
    val audioCacheManager: AudioCacheManager = koinInject()
    val requireDownloadNotifications = rememberDownloadPermissionGate()
    val listenTogetherManager = LocalListenTogetherManager.current
    val listenTogetherRole by listenTogetherManager?.role?.collectAsState()
        ?: remember { mutableStateOf(AndroidListenTogetherManager.RoomRole.NONE) }
    val isInListenTogetherRoom by listenTogetherManager?.isInRoom?.collectAsState()
        ?: remember { mutableStateOf(false) }
    val editablePlaylists by database.dao().editablePlaylistsByCreateDateAsc().collectAsState(initial = emptyList())

    var showPlaylistChooser by remember { mutableStateOf(false) }
    var showPlaybackSpeed by remember { mutableStateOf(false) }
    var downloadRefreshKey by remember { mutableIntStateOf(0) }
    var isDownloaded by remember(currentSong?.id) { mutableStateOf(false) }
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
                    if (com.metrolist.shared.state.GlobalYouTubeRepository.instance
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
        } else if (showPlaybackSpeed) {
            PlaybackSpeedPage(
                speed = playbackSpeed,
                onSpeedChange = onPlaybackSpeedChange,
                onBack = { showPlaybackSpeed = false },
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding =
                    PaddingValues(
                        bottom = 8.dp + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding(),
                    ),
            ) {
                item {
                    PlayerMenuHeader(
                        songTitle = songTitle,
                        artistName = artistName,
                        thumbnail = thumbnail,
                        onArtistClick =
                            firstArtistId?.let { artistId ->
                                {
                                    onNavigateToArtist(artistId)
                                    onDismiss()
                                }
                            },
                    )
                }

                item {
                    VolumeCard(
                        volume = volume,
                        onVolumeChange = onVolumeChange,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(12.dp))
                    PlayerMenuPrimaryActions(
                        actions =
                            listOfNotNull(
                                currentSong
                                    ?.takeUnless {
                                        isInListenTogetherRoom &&
                                            listenTogetherRole == AndroidListenTogetherManager.RoomRole.GUEST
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
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                if (isInListenTogetherRoom && listenTogetherRole == AndroidListenTogetherManager.RoomRole.GUEST) {
                    item {
                        Spacer(modifier = Modifier.height(12.dp))
                        PlayerMenuActionGroup(
                            actions =
                                listOf(
                                    PlayerMenuAction(
                                        icon = MetrolistIcons.AutoMirrored.Outlined.QueueMusic,
                                        title = stringResource(R.string.suggest_to_host),
                                        onClick = {
                                            currentSong?.toSongItem()?.let { listenTogetherManager?.suggestTrack(it) }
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
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(12.dp))
                    PlayerMenuActionGroup(
                        actions =
                            listOfNotNull(
                                firstArtistId?.let { artistId ->
                                    PlayerMenuAction(
                                        icon = MetrolistIcons.Outlined.Person,
                                        title = stringResource(R.string.view_artist),
                                        description = artistName,
                                        onClick = {
                                            onNavigateToArtist(artistId)
                                            onDismiss()
                                        },
                                    )
                                },
                                currentSong?.albumId?.let { albumId ->
                                    PlayerMenuAction(
                                        icon = MetrolistIcons.Outlined.Album,
                                        title = stringResource(R.string.view_album),
                                        description = currentSong.album?.takeIf { it.isNotBlank() },
                                        onClick = {
                                            onNavigateToAlbum(albumId)
                                            onDismiss()
                                        },
                                    )
                                },
                                PlayerMenuAction(
                                    icon = MetrolistIcons.Outlined.Info,
                                    title = stringResource(R.string.song_details),
                                    onClick = onShowSongDetails,
                                ),
                            ),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(12.dp))
                    PlayerMenuActionGroup(
                        actions =
                            buildList {
                                add(
                                    PlayerMenuAction(
                                        icon = MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd,
                                        title = stringResource(R.string.add_to_playlist),
                                        description = containingPlaylistName,
                                        onClick = { showPlaylistChooser = true },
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
                                        icon = MetrolistIcons.Filled.Remove,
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
                                                onDismiss()
                                            },
                                        ),
                                    )
                                }
                            },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                if (!isInListenTogetherRoom) {
                    item {
                        Spacer(modifier = Modifier.height(12.dp))
                        PlayerMenuActionGroup(
                            actions =
                                listOf(
                                    PlayerMenuAction(
                                        icon = MetrolistIcons.Outlined.Tune,
                                        title = stringResource(R.string.playback_speed_action),
                                        description = stringResource(R.string.playback_speed_description),
                                        onClick = { showPlaybackSpeed = true },
                                    ),
                                ),
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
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
    val speedDescription = stringResource(R.string.playback_speed_value, speed)
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                )
            }
            Text(
                text = stringResource(R.string.playback_speed),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(24.dp))
        Text(
            text = speedDescription,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Slider(
            value = speed.coerceIn(0.5f, 2f),
            onValueChange = { onSpeedChange((it * 20).roundToInt() / 20f) },
            valueRange = 0.5f..2f,
            steps = 29,
            modifier = Modifier.fillMaxWidth().semantics { stateDescription = speedDescription },
        )
    }
}

@Composable
private fun PlayerMenuHeader(
    songTitle: String,
    artistName: String,
    thumbnail: String?,
    onArtistClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(top = 12.dp, bottom = 28.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            if (thumbnail != null) {
                AsyncImage(
                    url = thumbnail,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
        }

        Spacer(modifier = Modifier.width(18.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = songTitle,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.basicMarquee(),
            )
            Text(
                text = artistName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .basicMarquee()
                        .clickable(enabled = onArtistClick != null) { onArtistClick?.invoke() },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VolumeCard(
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val volumePercent = (volume.coerceIn(0f, 1f) * 100).roundToInt()

    Surface(
        modifier = modifier.fillMaxWidth().height(64.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Slider(
                value = volume,
                onValueChange = onVolumeChange,
                valueRange = 0f..1f,
                modifier = Modifier.fillMaxWidth().semantics { stateDescription = "$volumePercent%" },
                colors =
                    SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
            )
        }
    }
}

@Composable
internal fun PlaylistChooser(
    playlists: List<Playlist>,
    onBack: () -> Unit,
    onChoosePlaylist: (Playlist) -> Unit,
    onCreatePlaylist: (suspend (String) -> Result<Playlist>)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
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
                                .onFailure { error ->
                                    Toast
                                        .makeText(
                                            context,
                                            resources.getString(
                                                R.string.could_not_create_playlist,
                                                error.message ?: resources.getString(R.string.error_unknown),
                                            ),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                }
                        }
                    },
                ) { Text(stringResource(R.string.create_playlist)) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    LazyColumn(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        contentPadding =
            PaddingValues(
                bottom = 8.dp + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding(),
            ),
    ) {
        item {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.add_to_playlist),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        if (onCreatePlaylist != null) {
            item {
                FilledTonalButton(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                ) {
                    Icon(MetrolistIcons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.create_playlist))
                }
            }
        }

        if (playlists.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                ) {
                    Text(
                        text = stringResource(R.string.no_editable_playlists),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            }
        } else {
            item {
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
    )
