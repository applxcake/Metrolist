/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.menu

import android.content.Intent
import android.media.audiofx.AudioEffect
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalListenTogetherManager
import com.metrolist.android.listentogether.AndroidListenTogetherManager
import com.metrolist.android.playback.AudioCacheManager
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.playback.SongDownloadManager
import com.metrolist.android.ui.component.Material3MenuGroup
import com.metrolist.android.ui.component.Material3MenuItemData
import com.metrolist.android.ui.download.rememberDownloadPermissionGate
import com.metrolist.android.viewmodels.AddSongToPlaylistResult
import com.metrolist.android.viewmodels.addSongToPlaylist
import com.metrolist.android.viewmodels.createEditablePlaylist
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.KIND_DOWNLOAD
import com.metrolist.shared.db.entities.Playlist
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_download
import com.metrolist.shared.generated.resources.add_to_playlist
import com.metrolist.shared.generated.resources.added_to_named_playlist
import com.metrolist.shared.generated.resources.adjust_audio_equalizer
import com.metrolist.shared.generated.resources.already_in_playlist_name
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.block_artist
import com.metrolist.shared.generated.resources.blocked_artists_count
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.could_not_add_to_playlist
import com.metrolist.shared.generated.resources.could_not_queue_download
import com.metrolist.shared.generated.resources.create_playlist
import com.metrolist.shared.generated.resources.dislike_song
import com.metrolist.shared.generated.resources.disliked_song
import com.metrolist.shared.generated.resources.download_not_found
import com.metrolist.shared.generated.resources.equalizer
import com.metrolist.shared.generated.resources.equalizer_not_found
import com.metrolist.shared.generated.resources.error_unknown
import com.metrolist.shared.generated.resources.listen_together
import com.metrolist.shared.generated.resources.music_video_quality_auto
import com.metrolist.shared.generated.resources.music_video_quality_resolution
import com.metrolist.shared.generated.resources.music_video_resolution
import com.metrolist.shared.generated.resources.music_video_resolution_current
import com.metrolist.shared.generated.resources.music_video_resolution_desc
import com.metrolist.shared.generated.resources.percent_symbol
import com.metrolist.shared.generated.resources.playback_speed
import com.metrolist.shared.generated.resources.playlist_name
import com.metrolist.shared.generated.resources.queued_song
import com.metrolist.shared.generated.resources.remove_dislike
import com.metrolist.shared.generated.resources.remove_download
import com.metrolist.shared.generated.resources.removed_dislike
import com.metrolist.shared.generated.resources.removed_download
import com.metrolist.shared.generated.resources.save
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.generated.resources.song_count
import com.metrolist.shared.generated.resources.song_details
import com.metrolist.shared.generated.resources.start_radio
import com.metrolist.shared.generated.resources.suggest_to_host
import com.metrolist.shared.generated.resources.suggested_to_host
import com.metrolist.shared.generated.resources.tempo_and_pitch
import com.metrolist.shared.generated.resources.unknown
import com.metrolist.shared.generated.resources.unknown_artist
import com.metrolist.shared.generated.resources.view_album
import com.metrolist.shared.generated.resources.volume
import com.metrolist.shared.listentogether.ListenTogetherRoomRole
import com.metrolist.shared.model.previewAspectRatio
import com.metrolist.shared.settings.MusicVideoQuality
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.displayName
import com.metrolist.shared.settings.targetHeight
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.ui.components.PlayerMenuActionGroup
import com.metrolist.shared.ui.components.PlayerMenuPrimaryActions
import com.metrolist.shared.ui.components.TempoPitchControls
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.equalizer.EqualizerDialog
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.ExpressiveMediaMenuHeader
import com.metrolist.shared.ui.menu.artistLinksText
import com.metrolist.shared.ui.menu.artistNavigationMenuAction
import com.metrolist.shared.ui.theme.ComponentShapes
import com.metrolist.shared.utils.formatPlaybackSpeed
import com.metrolist.shared.viewmodels.PlayerViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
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
    playbackPitch: Float,
    onPlaybackPitchChange: (Float) -> Unit,
    onDismiss: () -> Unit,
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToListenTogether: () -> Unit = {},
    onShowSongDetails: () -> Unit = onDismiss,
) {
    val equalizerNotFoundText = stringResource(Res.string.equalizer_not_found)
    val suggestedToHostText = stringResource(Res.string.suggested_to_host)

    val uiState by playerViewModel.uiState.collectAsState()
    val currentSong = uiState.currentSong
    val songTitle = currentSong?.title ?: stringResource(Res.string.unknown)
    val artistName = currentSong?.artists?.joinToString(", ") { it.displayName } ?: stringResource(Res.string.unknown_artist)
    val thumbnail = currentSong?.displayThumbnail
    val firstArtistId = currentSong?.artists?.firstOrNull()?.id
    val blockedArtistText = pluralStringResource(Res.plurals.blocked_artists_count, 1, 1)
    val dislikedText = stringResource(Res.string.disliked_song)
    val removedDislikeText = stringResource(Res.string.removed_dislike)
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

    val isGuest = isInListenTogetherRoom && listenTogetherRole == ListenTogetherRoomRole.GUEST

    val playerConnection = LocalPlayerConnection.current
    val currentPlaybackResource by playerConnection?.currentPlaybackResource?.collectAsState() ?: remember { mutableStateOf(null) }

    val editablePlaylists = rememberEditablePlaylists(database)

    var showPlaylistChooser by remember { mutableStateOf(false) }
    var showPlaybackSpeed by remember { mutableStateOf(false) }
    var showEqualizer by remember { mutableStateOf(false) }
    if (showEqualizer) {
        EqualizerDialog(
            onDismiss = { showEqualizer = false },
            onOpenSystemEqualizer = {
                val audioSessionId = playerConnection?.audioSessionId ?: 0
                val intent =
                    Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
                        putExtra(AudioEffect.EXTRA_AUDIO_SESSION, audioSessionId)
                        putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                        putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
                    }
                if (audioSessionId > 0 && intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                } else {
                    Toast.makeText(context, equalizerNotFoundText, Toast.LENGTH_SHORT).show()
                }
            },
            rememberProfilePicker = { onPicked -> rememberEqualizerProfilePicker(onPicked) },
        )
    }
    var showVideoResolution by remember { mutableStateOf(false) }
    var downloadRefreshKey by remember { mutableIntStateOf(0) }
    var isDownloaded by remember(currentSong?.id) { mutableStateOf(false) }
    val isDisliked = currentSong?.id?.let { SongLikeState.isDisliked(it) } ?: false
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

    val artistAction = artistNavigationMenuAction(currentSong?.artists.orEmpty(), onNavigateToArtist, onDismiss)
    MediaMenuBottomSheet(
        onDismissRequest = onDismiss,
        scrollContent = false,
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
                onChoosePlaylist = choosePlaylist@{ playlist ->
                    val song = currentSong?.toSongItem()
                    if (song != null) {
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
                        onDismiss()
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
                pitch = playbackPitch,
                onPitchChange = onPlaybackPitchChange,
                speedEnabled = !isInListenTogetherRoom,
                varispeed = Settings.shared.varispeed,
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
                // Header: title, artist, and thumbnail
                item {
                    ExpressiveMediaMenuHeader(
                        title = songTitle,
                        subtitle = artistName,
                        thumbnail = thumbnail,
                        thumbnailAspectRatio = currentSong?.toSongItem()?.previewAspectRatio ?: 1f,
                        subtitleLinks =
                            artistLinksText(currentSong?.artists.orEmpty()) {
                                onNavigateToArtist(it)
                                onDismiss()
                            },
                    )
                }

                // Volume Section
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp),
                        colors =
                            CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = stringResource(Res.string.volume),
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

                                Text(
                                    text =
                                        "${(volume.coerceIn(0f, 1f) * 100).roundToInt()}" +
                                            stringResource(Res.string.percent_symbol),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                        PlayerMenuAction(
                                            MetrolistIcons.Outlined.Sensors,
                                            stringResource(
                                                Res.string.start_radio,
                                            ),
                                            onClick = {
                                                playerViewModel.startRadio(song.toSongItem())
                                                onDismiss()
                                            },
                                        )
                                    },
                                PlayerMenuAction(
                                    MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd,
                                    stringResource(Res.string.add_to_playlist),
                                ) {
                                    showPlaylistChooser = true
                                },
                                PlayerMenuAction(MetrolistIcons.Outlined.Share, stringResource(Res.string.share)) {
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
                                        title = stringResource(Res.string.suggest_to_host),
                                        onClick = {
                                            currentSong?.toSongItem()?.let { AndroidListenTogetherManager.suggestTrack(it) }
                                            Toast
                                                .makeText(
                                                    context,
                                                    suggestedToHostText,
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
                                artistAction?.let(::add)
                                currentSong?.albumId?.let { albumId ->
                                    add(
                                        PlayerMenuAction(
                                            icon = MetrolistIcons.Outlined.Album,
                                            title = stringResource(Res.string.view_album),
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
                                        title = stringResource(Res.string.song_details),
                                        onClick = onShowSongDetails,
                                    ),
                                )
                            },
                    )
                }

                if (uiState.isVideoModeActive && !isInListenTogetherRoom) {
                    item {
                        PlayerMenuActionGroup(
                            actions =
                                listOf(
                                    PlayerMenuAction(
                                        icon = MetrolistIcons.Outlined.Tune,
                                        title = stringResource(Res.string.music_video_resolution),
                                        description = stringResource(Res.string.music_video_resolution_desc),
                                        onClick = { showVideoResolution = true },
                                    ),
                                ),
                        )
                    }
                }

                // Download/Remove Download
                item {
                    PlayerMenuActionGroup(
                        actions =
                            buildList {
                                add(
                                    PlayerMenuAction(
                                        icon =
                                            if (isDownloaded) {
                                                MetrolistIcons.Outlined.OfflinePin
                                            } else {
                                                MetrolistIcons.Outlined.Download
                                            },
                                        title =
                                            stringResource(
                                                if (isDownloaded) Res.string.remove_download else Res.string.action_download,
                                            ),
                                        onClick = {
                                            val song = currentSong?.toSongItem()
                                            if (song != null) {
                                                if (isDownloaded) {
                                                    coroutineScope.launch {
                                                        val removed = audioCacheManager.removeDownload(song.id)
                                                        Toast
                                                            .makeText(
                                                                context,
                                                                getString(
                                                                    if (removed) {
                                                                        Res.string.removed_download
                                                                    } else {
                                                                        Res.string.download_not_found
                                                                    },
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
                                                                        getString(
                                                                            Res.string.queued_song,
                                                                            song.title,
                                                                        )
                                                                    } else {
                                                                        getString(Res.string.could_not_queue_download)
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
                                        title = stringResource(if (isDisliked) Res.string.remove_dislike else Res.string.dislike_song),
                                        onClick = {
                                            playerViewModel.toggleDislikeCurrentSong()
                                            Toast
                                                .makeText(
                                                    context,
                                                    if (isDisliked) removedDislikeText else dislikedText,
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
                                            title = stringResource(Res.string.block_artist),
                                            description = artistName,
                                            onClick = {
                                                playerViewModel.blockCurrentArtist()
                                                Toast
                                                    .makeText(
                                                        context,
                                                        blockedArtistText,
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
                                    title = stringResource(Res.string.listen_together),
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
                                    title = stringResource(Res.string.equalizer),
                                    description = stringResource(Res.string.adjust_audio_equalizer),
                                    onClick = { showEqualizer = true },
                                ),
                                PlayerMenuAction(
                                    icon = MetrolistIcons.Outlined.Tune,
                                    title = stringResource(Res.string.tempo_and_pitch),
                                    onClick = { showPlaybackSpeed = true },
                                ),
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
    pitch: Float,
    onPitchChange: (Float) -> Unit,
    speedEnabled: Boolean,
    varispeed: Boolean,
    onBack: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(if (varispeed) Res.string.playback_speed else Res.string.tempo_and_pitch),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )

        TempoPitchControls(speed, pitch, onSpeedChange, onPitchChange, speedEnabled, varispeed, onDone = onBack)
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
                TextButton(onClick = onBack) { Text(stringResource(Res.string.back)) }
                Text(
                    text = stringResource(Res.string.music_video_resolution),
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
                                    stringResource(Res.string.music_video_resolution_current)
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
        MusicVideoQuality.AUTO -> stringResource(Res.string.music_video_quality_auto)
        MusicVideoQuality.P2160 -> "4K (2160p)"
        else -> stringResource(Res.string.music_video_quality_resolution, name.drop(1))
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaylistChooser(
    playlists: List<Playlist>,
    onBack: () -> Unit,
    onChoosePlaylist: suspend (Playlist) -> Unit,
    modifier: Modifier = Modifier,
    onCreatePlaylist: (suspend (String) -> Result<Playlist>)? = null,
) {
    val scope = rememberCoroutineScope()
    var choosing by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val resources = LocalResources.current

    fun choosePlaylist(playlist: Playlist) {
        if (choosing) return
        choosing = true
        scope.launch {
            try {
                onChoosePlaylist(playlist)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Toast
                    .makeText(
                        context,
                        getString(
                            Res.string.could_not_add_to_playlist,
                            playlist.title,
                            error.message ?: getString(Res.string.error_unknown),
                        ),
                        Toast.LENGTH_LONG,
                    ).show()
            } finally {
                choosing = false
            }
        }
    }
    var showCreateDialog by remember { mutableStateOf(false) }
    var playlistName by remember { mutableStateOf("") }

    if (showCreateDialog && onCreatePlaylist != null) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(stringResource(Res.string.create_playlist)) },
            text = {
                OutlinedTextField(
                    value = playlistName,
                    onValueChange = { playlistName = it },
                    label = { Text(stringResource(Res.string.playlist_name)) },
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
                                .onSuccess(::choosePlaylist)
                        }
                    },
                ) {
                    Text(stringResource(Res.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text(stringResource(Res.string.cancel)) }
            },
        )
    }

    Column(Modifier.fillMaxWidth()) {
        if (choosing) LinearProgressIndicator(Modifier.fillMaxWidth())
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
                        text = stringResource(Res.string.add_to_playlist),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    TextButton(onClick = onBack, enabled = !choosing) {
                        Text(stringResource(Res.string.cancel))
                    }
                }
            }

            if (onCreatePlaylist != null) {
                item {
                    Material3MenuGroup(
                        items =
                            listOf(
                                Material3MenuItemData(
                                    title = { Text(stringResource(Res.string.create_playlist)) },
                                    icon = {
                                        Icon(
                                            imageVector = MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick =
                                        if (choosing) {
                                            null
                                        } else {
                                            { showCreateDialog = true }
                                        },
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
                                    if (!playlist.thumbnailUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            url = playlist.thumbnailUrl,
                                            contentDescription = null,
                                            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(4.dp)),
                                            contentScale = ContentScale.Crop,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd,
                                            contentDescription = null,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                },
                                title = { Text(playlist.title) },
                                description = {
                                    Text(
                                        pluralStringResource(Res.plurals.song_count, playlist.songCount, playlist.songCount),
                                    )
                                },
                                onClick =
                                    if (choosing) {
                                        null
                                    } else {
                                        { choosePlaylist(playlist) }
                                    },
                            )
                        },
                )
            }
        }
    }
}

@Composable
private fun rememberEqualizerProfilePicker(onPicked: (fileName: String, content: String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                val (name, content) =
                    withContext(Dispatchers.IO) {
                        val resolver = context.contentResolver
                        val columns = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
                        val (name, size) =
                            resolver.query(uri, columns, null, null, null)?.use {
                                if (it.moveToFirst()) it.getString(0).orEmpty() to it.getLong(1) else null
                            } ?: (uri.lastPathSegment.orEmpty() to 0L)
                        // Profiles are a few hundred bytes; anything large is not one.
                        val content =
                            size.takeIf { it <= 1_000_000 }?.let {
                                runCatching { resolver.openInputStream(uri)?.use { String(it.readBytes()) } }.getOrNull()
                            }
                        name to content.orEmpty()
                    }
                onPicked(name, content)
            }
        }
    return { launcher.launch(arrayOf("text/*")) }
}
