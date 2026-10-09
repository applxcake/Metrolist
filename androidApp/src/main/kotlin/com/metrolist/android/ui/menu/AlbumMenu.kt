package com.metrolist.android.ui.menu

import android.widget.Toast
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.viewmodels.addSongToPlaylist
import com.metrolist.android.viewmodels.createEditablePlaylist
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.added_to_named_playlist
import com.metrolist.shared.generated.resources.could_not_add_to_playlist
import com.metrolist.shared.generated.resources.error_unknown
import com.metrolist.shared.generated.resources.home_load_item_failed
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.menu.MediaDownloadState
import com.metrolist.shared.ui.menu.MediaMenuSheetContent
import com.metrolist.shared.ui.menu.albumMediaMenuModel
import com.metrolist.shared.ui.menu.loadMediaItemSongs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumMenu(
    album: AlbumItem,
    onDismiss: () -> Unit,
    onPlay: (() -> Unit)? = null,
    onShuffle: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onDownload: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onGoToArtist: ((String) -> Unit)? = null,
    onHideFromLibrary: (() -> Unit)? = null,
    onExport: (() -> Unit)? = null,
    loadSongs: suspend () -> List<SongItem> = { loadMediaItemSongs(album) },
) {
    val database: MusicDatabase = koinInject()
    val playlists = rememberEditablePlaylists(database)
    val context = LocalContext.current
    var showPlaylistChooser by remember(album.id) { mutableStateOf(false) }
    var adding by remember(album.id) { mutableStateOf(false) }
    if (showPlaylistChooser) {
        AdaptiveModalBottomSheet(onDismissRequest = { if (!adding) onDismiss() }) {
            PlaylistChooser(
                playlists = playlists,
                onBack = { if (!adding) showPlaylistChooser = false },
                onCreatePlaylist =
                    if (GlobalYouTubeRepository.instance.canManagePlaylists()) {
                        { name -> createEditablePlaylist(database, name) }
                    } else {
                        null
                    },
                onChoosePlaylist = { playlist ->
                    if (!adding) {
                        adding = true

                        try {
                            withContext(Dispatchers.IO) {
                                val songs = loadSongs()
                                check(songs.isNotEmpty()) {
                                    getString(Res.string.home_load_item_failed, album.title)
                                }
                                songs.forEach { addSongToPlaylist(database, playlist, it) }
                            }
                            Toast
                                .makeText(
                                    context,
                                    getString(Res.string.added_to_named_playlist, playlist.title),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            onDismiss()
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
                            adding = false
                        }
                    }
                },
            )
        }
        return
    }
    val download = rememberMediaDownloadAction(album, onDownload)
    val pin = rememberSpeedDialToggle(album)
    val model =
        albumMediaMenuModel(
            album = album,
            onDismiss = { if (!download.isConfirming() && !showPlaylistChooser) onDismiss() },
            isPinned = pin.isPinned,
            downloadState = if (download.isDownloaded) MediaDownloadState.DOWNLOADED else MediaDownloadState.NOT_DOWNLOADED,
            onPlay = onPlay,
            onShuffle = onShuffle,
            onShare = onShare,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onAddToPlaylist = onAddToPlaylist ?: { showPlaylistChooser = true },
            onTogglePin = pin.toggle,
            onDownload = download.invoke,
            onHideFromLibrary = onHideFromLibrary,
            onExport = onExport,
            onGoToArtist = onGoToArtist,
        )
    MediaMenuBottomSheet(onDismissRequest = { if (!download.isConfirming()) onDismiss() }) {
        MediaMenuSheetContent(model)
    }
    download.confirmationDialog(onDismiss)
}
