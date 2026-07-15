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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalListenTogetherManager
import com.metrolist.android.listentogether.AndroidListenTogetherManager
import com.metrolist.android.playback.AudioCacheManager
import com.metrolist.android.playback.SongDownloadManager
import com.metrolist.android.ui.component.Material3MenuGroup
import com.metrolist.android.ui.component.Material3MenuItemData
import com.metrolist.android.ui.download.rememberDownloadPermissionGate
import com.metrolist.android.viewmodels.PlayerViewModel
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.ArtistEntity
import com.metrolist.shared.db.entities.KIND_DOWNLOAD
import com.metrolist.shared.db.entities.Playlist
import com.metrolist.shared.db.entities.SongArtistMap
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.ui.components.PlayerMenuActionGroup
import com.metrolist.shared.ui.components.PlayerMenuPrimaryActions
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.theme.ComponentShapes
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
    onDismiss: () -> Unit,
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToListenTogether: () -> Unit = {},
    onShowSongDetails: () -> Unit = onDismiss,
) {
    val uiState by playerViewModel.uiState.collectAsState()
    val currentSong = uiState.currentSong
    val songTitle = currentSong?.title ?: "Unknown"
    val artistName = currentSong?.artists?.joinToString(", ") { it.name } ?: "Unknown Artist"
    val thumbnail = currentSong?.displayThumbnail
    val firstArtistId = currentSong?.artists?.firstOrNull()?.id
    val isDisliked = currentSong?.id?.let(SongLikeState::isDisliked) == true
    val context = LocalContext.current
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
    var downloadRefreshKey by remember { mutableIntStateOf(0) }
    var isDownloaded by remember(currentSong?.id) { mutableStateOf(false) }
    var containingPlaylistName by remember(currentSong?.id) { mutableStateOf<String?>(null) }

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
                    val playlistIds = database.dao().playlistSongMaps(songId).map { it.playlistId }.toSet()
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
                onChoosePlaylist = { playlist ->
                    val song = currentSong?.toSongItem()
                    if (song != null) {
                        coroutineScope.launch {
                            val added = withContext(Dispatchers.IO) { addSongToPlaylistIfNeeded(database, playlist, song) }
                            Toast.makeText(
                                context,
                                if (added) "Added to ${playlist.title}" else "Already in ${playlist.title}",
                                Toast.LENGTH_SHORT,
                            ).show()
                            onDismiss()
                        }
                    }
                },
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(
                    bottom = 8.dp + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding(),
                ),
            ) {
                item {
                    PlayerMenuHeader(
                        songTitle = songTitle,
                        artistName = artistName,
                        thumbnail = thumbnail,
                        onArtistClick = firstArtistId?.let { artistId ->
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
                    Spacer(modifier = Modifier.height(24.dp))
                    PlayerMenuPrimaryActions(
                        actions = listOfNotNull(
                            currentSong
                            ?.takeUnless { isInListenTogetherRoom && listenTogetherRole == AndroidListenTogetherManager.RoomRole.GUEST }
                            ?.let { song ->
                                PlayerMenuAction(MetrolistIcons.Outlined.Sensors, "Start radio", onClick = {
                                    playerViewModel.startRadio(song.toSongItem())
                                    onDismiss()
                                })
                            },
                            PlayerMenuAction(MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd, "Add to playlist") {
                                showPlaylistChooser = true
                            },
                            PlayerMenuAction(MetrolistIcons.Outlined.Share, "Share") {
                                playerViewModel.shareSong()
                                onDismiss()
                            },
                        ),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                if (isInListenTogetherRoom && listenTogetherRole == AndroidListenTogetherManager.RoomRole.GUEST) {
                    item {
                        Spacer(modifier = Modifier.height(24.dp))
                        PlayerMenuActionGroup(
                            actions = listOf(
                                PlayerMenuAction(
                                    icon = MetrolistIcons.AutoMirrored.Outlined.QueueMusic,
                                    title = "Suggest to host",
                                    onClick = {
                                        currentSong?.toSongItem()?.let { listenTogetherManager?.suggestTrack(it) }
                                        Toast.makeText(context, "Suggested to host", Toast.LENGTH_SHORT).show()
                                        onDismiss()
                                    },
                                ),
                            ),
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(24.dp))
                        PlayerMenuActionGroup(
                            actions = listOfNotNull(
                            firstArtistId?.let { artistId -> PlayerMenuAction(
                                icon = MetrolistIcons.Outlined.Person,
                                title = "View artist",
                                description = artistName,
                                onClick = {
                                    onNavigateToArtist(artistId)
                                    onDismiss()
                                },
                            ) },
                            currentSong?.albumId?.let { albumId -> PlayerMenuAction(
                                icon = MetrolistIcons.Outlined.Album,
                                title = "View album",
                                description = currentSong.album?.takeIf { it.isNotBlank() },
                                onClick = {
                                    onNavigateToAlbum(albumId)
                                    onDismiss()
                                },
                            ) },
                            PlayerMenuAction(
                                icon = MetrolistIcons.Outlined.Info,
                                title = "Song details",
                                onClick = onShowSongDetails,
                            ),
                        ),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(24.dp))
                    PlayerMenuActionGroup(
                        actions = buildList {
                            add(PlayerMenuAction(
                                icon = MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd,
                                title = "Add to playlist",
                                description = containingPlaylistName,
                                onClick = { showPlaylistChooser = true },
                            ))
                            add(PlayerMenuAction(
                                icon = if (isDownloaded) MetrolistIcons.Outlined.LibraryAddCheck else MetrolistIcons.Outlined.Download,
                                title = if (isDownloaded) "Remove download" else "Download",
                                onClick = {
                                    val song = currentSong?.toSongItem()
                                    if (song != null) {
                                        if (isDownloaded) {
                                            coroutineScope.launch {
                                                val removed = audioCacheManager.removeDownload(song.id)
                                                Toast.makeText(
                                                    context,
                                                    if (removed) "Removed download" else "Download not found",
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                                downloadRefreshKey++
                                                onDismiss()
                                            }
                                        } else {
                                            requireDownloadNotifications {
                                                coroutineScope.launch {
                                                    val ok = downloadManager.download(song)
                                                    Toast.makeText(
                                                        context,
                                                        if (ok) "Queued ${song.title}" else "Could not queue download",
                                                        Toast.LENGTH_SHORT,
                                                    ).show()
                                                    if (ok) downloadRefreshKey++
                                                }
                                            }
                                            onDismiss()
                                        }
                                    }
                                },
                            ))
                            add(PlayerMenuAction(
                                icon = MetrolistIcons.Filled.Remove,
                                title = if (isDisliked) "Remove dislike" else "Dislike song",
                                onClick = {
                                    playerViewModel.toggleDislikeCurrentSong()
                                    Toast.makeText(
                                        context,
                                        if (isDisliked) "Removed dislike" else "Disliked song",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                    onDismiss()
                                },
                            ))
                            if (firstArtistId != null) {
                                add(PlayerMenuAction(
                                    icon = MetrolistIcons.Outlined.Block,
                                    title = "Block artist",
                                    description = artistName,
                                    onClick = {
                                        playerViewModel.blockCurrentArtist()
                                        onDismiss()
                                    },
                                ))
                            }
                        },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(24.dp))
                    PlayerMenuActionGroup(
                        actions = listOf(
                            PlayerMenuAction(
                                icon = MetrolistIcons.Outlined.Group,
                                title = "Listen together",
                                onClick = {
                                    onDismiss()
                                    onNavigateToListenTogether()
                                },
                            ),
                        ),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

            }
        }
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
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(top = 12.dp, bottom = 28.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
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
                modifier = Modifier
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
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Volume",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "$volumePercent%",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Slider(
                value = volume,
                onValueChange = onVolumeChange,
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
            )
        }
    }
}

@Composable
private fun PlaylistChooser(
    playlists: List<Playlist>,
    onBack: () -> Unit,
    onChoosePlaylist: (Playlist) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(
            bottom = 8.dp + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding(),
        ),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Add to playlist",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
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
                        text = "No editable playlists",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            }
        } else {
            item {
                Material3MenuGroup(
                    items = playlists.map { playlist ->
                        Material3MenuItemData(
                            icon = {
                                Icon(
                                    imageVector = MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd,
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp),
                                )
                            },
                            title = { Text(playlist.title) },
                            description = { Text("${playlist.songCount} songs") },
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
        duration = duration / 1000L,
        isExplicit = isExplicit,
    )

private suspend fun addSongToPlaylistIfNeeded(
    database: MusicDatabase,
    playlist: Playlist,
    song: SongItem,
): Boolean {
    val dao = database.dao()
    if (dao.checkInPlaylist(playlist.id, song.id) > 0) return false

    dao.upsert(
        SongEntity(
            id = song.id,
            title = song.title,
            duration = song.duration?.toInt() ?: -1,
            thumbnailUrl = song.thumbnail,
            albumId = song.album?.id,
            albumName = song.album?.name,
            explicit = song.isExplicit,
            libraryAddToken = song.libraryAddToken,
            libraryRemoveToken = song.libraryRemoveToken,
            isVideo = song.musicVideoType != null && song.musicVideoType != "MUSIC_VIDEO_TYPE_ATV",
        ),
    )
    song.artists.forEachIndexed { index, artist ->
        val artistId = artist.id ?: return@forEachIndexed
        dao.upsert(ArtistEntity(id = artistId, name = artist.name, thumbnailUrl = artist.thumbnail))
        dao.upsert(SongArtistMap(songId = song.id, artistId = artistId, position = index))
    }
    dao.addSongToPlaylist(playlist, listOf(song.id))
    return true
}
