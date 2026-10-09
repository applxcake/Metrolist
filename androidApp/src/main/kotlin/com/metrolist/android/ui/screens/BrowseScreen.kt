package com.metrolist.android.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.components.handleItemClick
import com.metrolist.android.ui.menu.AlbumMenu
import com.metrolist.android.ui.menu.ArtistMenu
import com.metrolist.android.ui.menu.PlaylistMenu
import com.metrolist.android.ui.menu.SongMenu
import com.metrolist.android.utils.startActivitySafely
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.error
import com.metrolist.shared.generated.resources.share_album
import com.metrolist.shared.generated.resources.share_song
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.BrowsePageData
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.screens.BrowseContent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
fun BrowseScreen(
    browseId: String,
    params: String? = null,
    title: String? = null,
    onBackClick: () -> Unit = {},
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToPlaylist: (String, String?) -> Unit = { _, _ -> },
    onNavigateToPodcast: (String) -> Unit = {},
    onNavigateToBrowse: (String, String?, String) -> Unit = { _, _, _ -> },
) {
    val shareAlbumText = stringResource(Res.string.share_album)
    val shareSongText = stringResource(Res.string.share_song)

    var page by remember(browseId, params, title) { mutableStateOf(BrowsePageData(title = title)) }
    var isLoading by remember(browseId, params) { mutableStateOf(true) }
    var isLoadingMore by remember(browseId, params) { mutableStateOf(false) }
    var loadMoreFailed by remember(browseId, params) { mutableStateOf(false) }
    var loadFailed by remember(browseId, params) { mutableStateOf(false) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var selectedMenuSong by remember { mutableStateOf<SongItem?>(null) }
    var selectedMenuAlbum by remember { mutableStateOf<AlbumItem?>(null) }
    var selectedMenuArtist by remember { mutableStateOf<ArtistItem?>(null) }
    var selectedMenuPlaylist by remember { mutableStateOf<PlaylistItem?>(null) }
    val playerConnection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(browseId, params, title, reloadKey) {
        isLoading = true
        loadFailed = false
        try {
            val loaded = GlobalYouTubeRepository.instance.getBrowsePageData(browseId, params, title)
            page = loaded.copy(sections = BlockedContent.filterSections(loaded.sections))
        } catch (throwable: CancellationException) {
            throw throwable
        } catch (_: Exception) {
            loadFailed = true
        } finally {
            isLoading = false
        }
    }

    val loadMore = {
        val continuation = page.continuation
        if (continuation != null && !isLoadingMore) {
            isLoadingMore = true
            loadMoreFailed = false
            scope.launch {
                try {
                    val (sections, next) =
                        GlobalYouTubeRepository.instance.getHomeSectionsContinuation(
                            continuation,
                            isPersonal = true,
                        )
                    page = page.copy(sections = page.sections + BlockedContent.filterSections(sections), continuation = next)
                } catch (throwable: CancellationException) {
                    throw throwable
                } catch (_: Exception) {
                    loadMoreFailed = true
                } finally {
                    isLoadingMore = false
                }
            }
        }
    }

    BrowseContent(
        page = page,
        title = page.title ?: title,
        isLoading = isLoading,
        isLoadingMore = isLoadingMore,
        error = stringResource(Res.string.error).takeIf { loadFailed },
        onRetry = { reloadKey++ },
        onBackClick = onBackClick,
        onItemClick = { item, _ ->
            handleItemClick(
                item,
                onNavigateToAlbum,
                onNavigateToArtist,
                onNavigateToPlaylist,
                onNavigateToPodcast,
                playerConnection,
                scope,
                onNavigateToBrowse,
            )
        },
        onItemLongClick = {
            if (it is SongItem) selectedMenuSong = it
            if (it is AlbumItem) selectedMenuAlbum = it
            if (it is ArtistItem) selectedMenuArtist = it
            if (it is PlaylistItem) selectedMenuPlaylist = it
        },
        onSectionClick = { section ->
            section.browseId?.let { onNavigateToBrowse(it, section.params, section.title) }
        },
        loadMoreError = stringResource(Res.string.error).takeIf { loadMoreFailed },
        onLoadMore = loadMore,
        onLoadMoreRetry = loadMore,
        contentPadding = PaddingValues(bottom = LocalMiniPlayerBottomInset.current),
    )

    val context = LocalContext.current

    fun withAlbumSongs(
        album: AlbumItem,
        action: (List<SongItem>) -> Unit,
    ) {
        scope.launch {
            GlobalYouTubeRepository.instance
                .getAlbum(album.id)
                ?.songs
                ?.takeIf { it.isNotEmpty() }
                ?.let(action)
        }
    }

    selectedMenuArtist?.let { artist ->
        ArtistMenu(
            artist = artist,
            onDismiss = { selectedMenuArtist = null },
            onShuffle = {
                scope.launch {
                    playerConnection?.shuffleQueue(
                        GlobalYouTubeRepository.instance.getArtistSongs(artist.id),
                        artist.title,
                        songsOnly = true,
                    )
                }
            },
        )
    }
    selectedMenuPlaylist?.let { playlist ->
        PlaylistMenu(
            playlist = playlist,
            onDismiss = { selectedMenuPlaylist = null },
            onPlay = { playerConnection?.playPlaylist(playlist.id, playlist.title) },
            onShuffle = { playerConnection?.playPlaylist(playlist.id, playlist.title, shuffle = true) },
        )
    }
    selectedMenuAlbum?.let { album ->
        AlbumMenu(
            album = album,
            onDismiss = { selectedMenuAlbum = null },
            onPlay = { playerConnection?.playAlbum(album.id, album.title) },
            onShuffle = { playerConnection?.playAlbum(album.id, album.title, shuffle = true) },
            onShare = {
                val chooser =
                    Intent
                        .createChooser(
                            Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "https://music.youtube.com/browse/${album.id}")
                            },
                            shareAlbumText,
                        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                context.startActivitySafely(chooser)
            },
            onPlayNext = {
                withAlbumSongs(album) { songs -> playerConnection?.addToQueue(songs, playNext = true) }
            },
            onAddToQueue = { withAlbumSongs(album) { songs -> playerConnection?.addToQueue(songs) } },
            onGoToArtist = onNavigateToArtist,
        )
    }
    selectedMenuSong?.let { song ->
        SongMenu(
            song = song,
            isLiked = false,
            onDismiss = { selectedMenuSong = null },
            onPlayNext = { playerConnection?.addToQueue(song, playNext = true) },
            onAddToQueue = { playerConnection?.addToQueue(song) },
            onShare = {
                val chooser =
                    Intent
                        .createChooser(
                            Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "https://music.youtube.com/watch?v=${song.id}")
                            },
                            shareSongText,
                        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                context.startActivitySafely(chooser)
            },
            onGoToAlbum = { song.album?.id?.let(onNavigateToAlbum) },
            onGoToArtist = onNavigateToArtist,
        )
    }
}
