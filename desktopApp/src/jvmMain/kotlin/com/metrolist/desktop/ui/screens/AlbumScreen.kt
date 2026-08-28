/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.ui.components.AlbumContextMenu
import com.metrolist.desktop.ui.components.SongContextMenu
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.songs
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.AlbumLikeState
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.cursorContextMenu
import com.metrolist.shared.ui.menu.rememberCursorContextMenuState
import com.metrolist.shared.ui.navigation.LocalNavigator
import com.metrolist.shared.ui.screens.AlbumContent
import com.metrolist.shared.ui.screens.AlbumContentText
import org.jetbrains.compose.resources.stringResource

@Composable
private fun getAlbumContentText(): AlbumContentText {
    val playLabel = stringResource(Res.string.play)
    return AlbumContentText(
        play = playLabel,
        shuffle = "Shuffle",
        addToFavorites = "Add to favorites",
        removeFromFavorites = "Remove from favorites",
        songs = stringResource(Res.string.songs),
        otherVersions = "Other versions",
        showMore = "Show more",
        showLess = "Show less",
    )
}

@Composable
fun AlbumScreen(
    albumId: String,
    colorScheme: ColorScheme,
) {
    val navigator = LocalNavigator.current
    LaunchedEffect(albumId) {
        AlbumLikeState.syncAlbumLikedState(albumId)
    }

    if (PlaylistAlbumState.isAlbumLoading || PlaylistAlbumState.albumPageData == null) {
        LoadingScreen()
        return
    }

    val page = PlaylistAlbumState.albumPageData ?: return
    val album = page.album
    val songs = page.songs
    val listState = HomeState.rememberListState("album_$albumId")
    val isFavorite = AlbumLikeState.isAlbumLiked(album.id)
    val songMenu = rememberCursorContextMenuState()
    var menuSong by remember { mutableStateOf<SongItem?>(null) }

    Box(Modifier.fillMaxSize().cursorContextMenu(songMenu, openOnSecondaryClick = false)) {
        AlbumContent(
            album = album,
            songs = songs,
            text = getAlbumContentText(),
            isFavorite = isFavorite,
            onPlayAll = { if (songs.isNotEmpty()) PlayerState.playTrack(songs[0], songs) },
            onShuffle = {
                if (songs.isNotEmpty()) {
                    val shuffled = songs.shuffled()
                    PlayerState.playTrack(shuffled[0], shuffled)
                }
            },
            onFavorite = { AlbumLikeState.toggleAlbumLike(album, songs) },
            onArtistClick = { ArtistState.fetchArtistData(it) },
            onTrackClick = { song, _ -> PlayerState.playTrack(song, songs) },
            onTrackMenuClick = {
                menuSong = it
                songMenu.open()
            },
            onBackClick = { navigator.goBack() },
            listState = listState,
            currentSongId = PlayerState.currentTrack?.id,
            isPlaying = PlayerState.isPlaying,
            description = page.description,
            otherVersions = page.otherVersions,
            onAlbumClick = { PlaylistAlbumState.fetchAlbumData(it) },
        )
        menuSong?.let { song ->
            SongContextMenu(
                song = song,
                expanded = songMenu.expanded,
                offset = songMenu.offset,
                onDismiss = songMenu::dismiss,
            )
        }
    }
}
