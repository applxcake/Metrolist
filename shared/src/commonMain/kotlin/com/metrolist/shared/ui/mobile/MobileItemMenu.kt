package com.metrolist.shared.ui.mobile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.dismiss
import com.metrolist.shared.generated.resources.error
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.menu.DismissMediaSheetOnBack
import com.metrolist.shared.ui.menu.MediaDownloadState
import com.metrolist.shared.ui.menu.MediaMenuSheetContent
import com.metrolist.shared.ui.menu.albumMediaMenuModel
import com.metrolist.shared.ui.menu.artistMediaMenuModel
import com.metrolist.shared.ui.menu.loadMediaItemSongs
import com.metrolist.shared.ui.menu.playlistMediaMenuModel
import com.metrolist.shared.ui.menu.podcastMediaMenuModel
import com.metrolist.shared.ui.menu.rememberSpeedDialToggle
import com.metrolist.shared.ui.menu.songMediaMenuModel
import com.metrolist.shared.ui.playback.PlaybackController
import com.metrolist.shared.ui.theme.ComponentShapes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import com.metrolist.shared.db.entities.toSongItem as storedSongToSongItem

private suspend fun loadPlaylistSongsForDownload(
    item: PlaylistItem,
    database: MusicDatabase,
): List<SongItem> {
    val songs =
        if (item.isLocal) {
            database
                .dao()
                .playlistSongs(item.id)
                .first()
                .map { it.song.storedSongToSongItem() }
        } else {
            loadMediaItemSongs(item)
        }
    return songs.filterNot(SongItem::isLocal)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MobileItemMenu(
    item: YTItem,
    removeFromPlaylist: (() -> Unit)?,
    database: MusicDatabase,
    playbackController: PlaybackController,
    downloadedSongIds: Set<String>,
    onDownloadSong: (SongItem) -> Unit,
    onRemoveDownloads: (List<String>) -> Unit,
    onDownloadSongs: (List<SongItem>) -> Unit,
    onDownloadPlaylist: (String) -> Unit,
    onRemovePlaylistDownloads: (String, List<String>) -> Unit,
    onDismiss: () -> Unit,
    onAddToPlaylist: (SongItem) -> Unit,
    onOpenItem: (YTItem) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String, String) -> Unit,
    onCopyText: (String) -> Unit,
    scope: CoroutineScope,
) {
    when (item) {
        is SongItem, is EpisodeItem -> {
            val song = item as? SongItem ?: (item as EpisodeItem).toSongItem()
            val likedSongs by SongLikeState.likedSongsFlow.collectAsState()
            val pin = rememberSpeedDialToggle(song, database)
            val sheetState = rememberBottomSheetState(SheetValue.Hidden)
            ModalBottomSheet(
                sheetState = sheetState,
                properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
                onDismissRequest = { onDismiss() },
                shape = ComponentShapes.BottomSheetShape,
            ) {
                DismissMediaSheetOnBack(sheetState, onDismiss)
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 16.dp),
                ) {
                    MediaMenuSheetContent(
                        songMediaMenuModel(
                            song = song,
                            onDismiss = { onDismiss() },
                            isLiked = likedSongs.any { it.id == song.id },
                            isDisliked = SongLikeState.isDisliked(song.id),
                            isPinned = pin.isPinned,
                            downloadState =
                                if (song.id in
                                    downloadedSongIds
                                ) {
                                    MediaDownloadState.DOWNLOADED
                                } else {
                                    MediaDownloadState.NOT_DOWNLOADED
                                },
                            onDownload =
                                if (song.isLocal) {
                                    null
                                } else {
                                    {
                                        if (song.id in
                                            downloadedSongIds
                                        ) {
                                            onRemoveDownloads(listOf(song.id))
                                        } else {
                                            onDownloadSong(song)
                                        }
                                    }
                                },
                            onPlay = { playbackController.play(song) },
                            onLike = { SongLikeState.toggleLike(song) },
                            onDislike = { SongLikeState.toggleDislike(song) },
                            onStartRadio = { playbackController.startRadio(song) },
                            onShare = {
                                onCopyText("https://music.youtube.com/watch?v=${song.id}")
                            },
                            onPlayNext = { playbackController.playNext(listOf(song)) },
                            onAddToQueue = { playbackController.addToQueue(listOf(song)) },
                            onTogglePin = pin.toggle,
                            onAddToPlaylist = {
                                onAddToPlaylist(song)
                                onDismiss()
                            },
                            onGoToArtist = { artistId ->
                                onDismiss()
                                onOpenArtist(artistId)
                            },
                            onGoToAlbum =
                                song.album?.id?.let { albumId ->
                                    {
                                        onDismiss()
                                        onOpenAlbum(albumId, song.album.name)
                                    }
                                },
                            onRemove =
                                removeFromPlaylist?.let { remove ->
                                    {
                                        onDismiss()
                                        remove()
                                    }
                                },
                        ),
                    )
                }
            }
        }

        is PlaylistItem -> {
            val pin = rememberSpeedDialToggle(item, database)
            var playlistSongs by remember(item, database) { mutableStateOf<List<SongItem>?>(null) }
            LaunchedEffect(item, database) {
                playlistSongs =
                    try {
                        loadPlaylistSongsForDownload(item, database)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        null
                    }
            }
            val playlistId = item.id.removePrefix("VL")
            val availableSongs = playlistSongs.orEmpty()
            val playlistIsDownloaded =
                availableSongs.isNotEmpty() && availableSongs.all { it.id in downloadedSongIds }
            val playlistDownloadState =
                if (playlistIsDownloaded) MediaDownloadState.DOWNLOADED else MediaDownloadState.NOT_DOWNLOADED
            val downloadPlaylistAction: (() -> Unit)? =
                playlistSongs?.takeIf { it.isNotEmpty() }?.let { songs ->
                    {
                        onDismiss()
                        scope.launch {
                            if (playlistIsDownloaded) {
                                onRemovePlaylistDownloads(item.id, songs.map(SongItem::id))
                            } else if (!item.isLocal && (playlistId.startsWith("PL") || playlistId == "LM")) {
                                onDownloadPlaylist(item.id)
                            } else {
                                onDownloadSongs(songs)
                            }
                        }
                    }
                }
            val sheetState = rememberBottomSheetState(SheetValue.Hidden)
            ModalBottomSheet(
                sheetState = sheetState,
                properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
                onDismissRequest = { onDismiss() },
                shape = ComponentShapes.BottomSheetShape,
            ) {
                DismissMediaSheetOnBack(sheetState, onDismiss)
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 16.dp),
                ) {
                    MediaMenuSheetContent(
                        playlistMediaMenuModel(
                            playlist = item,
                            onDismiss = { onDismiss() },
                            isPinned = pin.isPinned,
                            downloadState = playlistDownloadState,
                            onDownload = downloadPlaylistAction,
                            onPlay = {
                                onDismiss()
                                onOpenItem(item)
                            },
                            onShuffle = {
                                onDismiss()
                                scope.launch {
                                    val songs = runCatching { loadMediaItemSongs(item) }.getOrDefault(emptyList())
                                    if (songs.isNotEmpty()) {
                                        val shuffled = songs.shuffled()
                                        playbackController.play(shuffled.first(), shuffled)
                                    }
                                }
                            },
                            onPlayNext = {
                                onDismiss()
                                scope.launch {
                                    val songs = runCatching { loadMediaItemSongs(item) }.getOrDefault(emptyList())
                                    if (songs.isNotEmpty()) playbackController.playNext(songs)
                                }
                            },
                            onAddToQueue = {
                                onDismiss()
                                scope.launch {
                                    val songs = runCatching { loadMediaItemSongs(item) }.getOrDefault(emptyList())
                                    if (songs.isNotEmpty()) playbackController.addToQueue(songs)
                                }
                            },
                            onTogglePin = pin.toggle,
                            onShare = {
                                onDismiss()
                                onCopyText("https://music.youtube.com/playlist?list=${item.id}")
                            },
                        ),
                    )
                }
            }
        }

        is AlbumItem -> {
            val pin = rememberSpeedDialToggle(item, database)
            var albumSongs by remember(item) { mutableStateOf<List<SongItem>?>(null) }
            LaunchedEffect(item) {
                albumSongs =
                    try {
                        loadMediaItemSongs(item).filterNot(SongItem::isLocal)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        null
                    }
            }
            val albumIsDownloaded =
                !albumSongs.isNullOrEmpty() && albumSongs.orEmpty().all { it.id in downloadedSongIds }
            val downloadAlbumAction: (() -> Unit)? =
                albumSongs?.takeIf { it.isNotEmpty() }?.let { songs ->
                    {
                        onDismiss()
                        if (albumIsDownloaded) onRemoveDownloads(songs.map(SongItem::id)) else onDownloadSongs(songs)
                    }
                }
            val sheetState = rememberBottomSheetState(SheetValue.Hidden)
            ModalBottomSheet(
                sheetState = sheetState,
                properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
                onDismissRequest = { onDismiss() },
                shape = ComponentShapes.BottomSheetShape,
            ) {
                DismissMediaSheetOnBack(sheetState, onDismiss)
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 16.dp),
                ) {
                    MediaMenuSheetContent(
                        albumMediaMenuModel(
                            album = item,
                            onDismiss = { onDismiss() },
                            isPinned = pin.isPinned,
                            downloadState =
                                if (albumIsDownloaded) MediaDownloadState.DOWNLOADED else MediaDownloadState.NOT_DOWNLOADED,
                            onDownload = downloadAlbumAction,
                            onPlay = {
                                onDismiss()
                                onOpenItem(item)
                            },
                            onShuffle = {
                                onDismiss()
                                scope.launch {
                                    val songs = runCatching { loadMediaItemSongs(item) }.getOrDefault(emptyList())
                                    if (songs.isNotEmpty()) {
                                        val shuffled = songs.shuffled()
                                        playbackController.play(shuffled.first(), shuffled)
                                    }
                                }
                            },
                            onPlayNext = {
                                onDismiss()
                                scope.launch {
                                    val songs = runCatching { loadMediaItemSongs(item) }.getOrDefault(emptyList())
                                    if (songs.isNotEmpty()) playbackController.playNext(songs)
                                }
                            },
                            onAddToQueue = {
                                onDismiss()
                                scope.launch {
                                    val songs = runCatching { loadMediaItemSongs(item) }.getOrDefault(emptyList())
                                    if (songs.isNotEmpty()) playbackController.addToQueue(songs)
                                }
                            },
                            onTogglePin = pin.toggle,
                            onShare = {
                                onDismiss()
                                onCopyText("https://music.youtube.com/browse/${item.id}")
                            },
                            onGoToArtist = { artistId ->
                                onDismiss()
                                onOpenArtist(artistId)
                            },
                        ),
                    )
                }
            }
        }

        is ArtistItem -> {
            val pin = rememberSpeedDialToggle(item, database)
            val sheetState = rememberBottomSheetState(SheetValue.Hidden)
            ModalBottomSheet(
                sheetState = sheetState,
                properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
                onDismissRequest = { onDismiss() },
                shape = ComponentShapes.BottomSheetShape,
            ) {
                DismissMediaSheetOnBack(sheetState, onDismiss)
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 16.dp),
                ) {
                    MediaMenuSheetContent(
                        artistMediaMenuModel(
                            artist = item,
                            onDismiss = { onDismiss() },
                            isPinned = pin.isPinned,
                            onPlay = {
                                onDismiss()
                                onOpenItem(item)
                            },
                            onShuffle = {
                                onDismiss()
                                scope.launch {
                                    val songs = runCatching { loadMediaItemSongs(item) }.getOrDefault(emptyList())
                                    if (songs.isNotEmpty()) {
                                        val shuffled = songs.shuffled()
                                        playbackController.play(shuffled.first(), shuffled, songsOnly = true)
                                    }
                                }
                            },
                            onPlayNext = {
                                onDismiss()
                                scope.launch {
                                    val songs = runCatching { loadMediaItemSongs(item) }.getOrDefault(emptyList())
                                    if (songs.isNotEmpty()) playbackController.playNext(songs)
                                }
                            },
                            onAddToQueue = {
                                onDismiss()
                                scope.launch {
                                    val songs = runCatching { loadMediaItemSongs(item) }.getOrDefault(emptyList())
                                    if (songs.isNotEmpty()) playbackController.addToQueue(songs)
                                }
                            },
                            onTogglePin = pin.toggle,
                            onShare = {
                                onDismiss()
                                onCopyText("https://music.youtube.com/channel/${item.id}")
                            },
                        ),
                    )
                }
            }
        }

        is PodcastItem -> {
            val pin = rememberSpeedDialToggle(item, database)
            val sheetState = rememberBottomSheetState(SheetValue.Hidden)
            ModalBottomSheet(
                sheetState = sheetState,
                properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
                onDismissRequest = { onDismiss() },
                shape = ComponentShapes.BottomSheetShape,
            ) {
                DismissMediaSheetOnBack(sheetState, onDismiss)
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 16.dp),
                ) {
                    MediaMenuSheetContent(
                        podcastMediaMenuModel(
                            podcast = item,
                            onDismiss = { onDismiss() },
                            isPinned = pin.isPinned,
                            onPlay = {
                                onDismiss()
                                scope.launch {
                                    val songs = runCatching { loadMediaItemSongs(item) }.getOrDefault(emptyList())
                                    if (songs.isNotEmpty()) {
                                        playbackController.play(songs.first(), songs)
                                    }
                                }
                            },
                            onShuffle = {
                                onDismiss()
                                scope.launch {
                                    val songs = runCatching { loadMediaItemSongs(item) }.getOrDefault(emptyList())
                                    if (songs.isNotEmpty()) {
                                        val shuffled = songs.shuffled()
                                        playbackController.play(shuffled.first(), shuffled)
                                    }
                                }
                            },
                            onPlayNext = {
                                onDismiss()
                                scope.launch {
                                    val songs = runCatching { loadMediaItemSongs(item) }.getOrDefault(emptyList())
                                    if (songs.isNotEmpty()) playbackController.playNext(songs)
                                }
                            },
                            onAddToQueue = {
                                onDismiss()
                                scope.launch {
                                    val songs = runCatching { loadMediaItemSongs(item) }.getOrDefault(emptyList())
                                    if (songs.isNotEmpty()) playbackController.addToQueue(songs)
                                }
                            },
                            onTogglePin = pin.toggle,
                            onShare = {
                                onDismiss()
                                onCopyText("https://music.youtube.com/browse/${item.id}")
                            },
                        ),
                    )
                }
            }
        }

        else -> {
            AlertDialog(
                onDismissRequest = { onDismiss() },
                title = { Text(item.title) },
                confirmButton = {
                    TextButton(onClick = {
                        onDismiss()
                        onOpenItem(item)
                    }) { Text(stringResource(Res.string.play)) }
                },
                dismissButton = {
                    TextButton(onClick = { onDismiss() }) { Text(stringResource(Res.string.dismiss)) }
                },
            )
        }
    }
}
