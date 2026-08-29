package com.metrolist.desktop.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.BrowseState
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.state.PodcastState
import com.metrolist.desktop.ui.components.ArtistContextMenu
import com.metrolist.desktop.ui.components.SongContextMenu
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistSource
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.menu.cursorContextMenu
import com.metrolist.shared.ui.menu.rememberCursorContextMenuState
import com.metrolist.shared.ui.screens.ArtistContent
import com.metrolist.shared.ui.screens.ArtistScreenLayout

@Composable
fun ArtistScreen(colorScheme: ColorScheme) {
    val artist = ArtistState.artistData["header"]?.firstOrNull() as? ArtistItem
    val songs =
        remember(ArtistState.artistData) {
            ArtistState.artistData.values
                .flatten()
                .filterIsInstance<SongItem>()
                .distinctBy { it.id }
        }
    val artistMenu = rememberCursorContextMenuState()
    val songMenu = rememberCursorContextMenuState()
    val selectedSong = remember { mutableStateOf<SongItem?>(null) }

    Box(Modifier.fillMaxSize().cursorContextMenu(artistMenu, openOnSecondaryClick = false)) {
        ArtistScreenLayout(
            isLoading = ArtistState.isArtistLoading,
            hasContent = artist != null,
            errorMessage = null,
            onRefresh = {
                ArtistState.selectedArtistId?.let { ArtistState.fetchArtistData(it, addToHistory = false) }
            },
            onBackClick = null,
        ) {
            val loadedArtist = artist ?: return@ArtistScreenLayout
            val banner =
                ArtistState.artistBannerCache[loadedArtist.id]
                    ?: when (ArtistState.artistBannerSource) {
                        ArtistSource.YOUTUBE -> {
                            loadedArtist.banner ?: loadedArtist.thumbnail
                        }

                        ArtistSource.LASTFM -> {
                            ArtistState.selectedLastFmPhotoUrl ?: loadedArtist.banner ?: loadedArtist.thumbnail
                        }

                        ArtistSource.CUSTOM -> {
                            ArtistState.getCustomArtistBanner(loadedArtist.id) ?: loadedArtist.banner ?: loadedArtist.thumbnail
                        }

                        else -> {
                            loadedArtist.banner ?: loadedArtist.thumbnail
                        }
                    }
            ArtistContent(
                artist =
                    loadedArtist.copy(
                        banner = banner,
                        monthlyListeners = loadedArtist.monthlyListeners?.takeIf(String::isNotBlank) ?: ArtistState.artistLastFmListeners,
                    ),
                sections = ArtistState.artistData,
                onItemClick = { openArtistItem(it, songs) },
                onItemLongClick = {
                    if (it is SongItem) {
                        selectedSong.value = it
                        songMenu.open()
                    }
                },
                onViewAllClick = { title ->
                    ArtistState.artistSectionBrowseIds[title]?.let { (browseId, params) ->
                        browseId?.let { BrowseState.fetchBrowseData(it, params, title) }
                    }
                },
                onPlayItem = { if (it is AlbumItem) PlaylistAlbumState.playAlbum(it.id) },
                onBackClick = null,
                onMenuClick = artistMenu::open,
                onShuffleClick = ArtistState::shuffleArtistSongs,
                onMixClick = ArtistState::startArtistRadio,
                viewAllSectionTitles = ArtistState.artistSectionBrowseIds.filterValues { it.first != null }.keys,
                isSubscribed = ArtistState.artistIsSubscribed,
                showSubscribe = true,
                onSubscribeClick = ArtistState::toggleArtistSubscription,
                showMonthlyListeners = Settings.shared.showMonthlyListeners,
                showSubscriberCount = Settings.shared.showArtistSubscriberCount,
                genres = ArtistState.artistGenres,
                photos = if (Settings.shared.showArtistPhotos) ArtistState.artistPhotos else emptyList(),
                selectedPhotoUrl = ArtistState.selectedLastFmPhotoUrl,
                onPhotoClick = { if (it.source == "Last.fm") ArtistState.selectLastFmPhoto(it.url) },
                listState = HomeState.rememberListState("artist_${loadedArtist.id}"),
            )
        }

        if (artist != null) {
            ArtistContextMenu(
                artist = artist,
                expanded = artistMenu.expanded,
                offset = artistMenu.offset,
                isSubscribed = ArtistState.artistIsSubscribed,
                onToggleSubscription = ArtistState::toggleArtistSubscription,
                onDismiss = artistMenu::dismiss,
            )
        }
        selectedSong.value?.let { song ->
            SongContextMenu(
                song = song,
                expanded = songMenu.expanded,
                offset = songMenu.offset,
                onDismiss = {
                    songMenu.dismiss()
                    selectedSong.value = null
                },
            )
        }
    }
}

private fun openArtistItem(
    item: YTItem,
    songs: List<SongItem>,
) {
    when (item) {
        is SongItem -> PlayerState.playTrack(item, songs)
        is AlbumItem -> PlaylistAlbumState.fetchAlbumData(item.id)
        is ArtistItem -> ArtistState.fetchArtistData(item.id)
        is PlaylistItem -> PlaylistAlbumState.fetchPlaylistData(item.id, item.thumbnail)
        is BrowseItem -> BrowseState.fetchBrowseData(item.id, item.params, item.title)
        is PodcastItem -> PodcastState.fetch(item.id)
        is EpisodeItem -> PlayerState.playTrack(item.toSongItem())
    }
}
