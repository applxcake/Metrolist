@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.metrolist.android.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import com.metrolist.android.LocalIsTv
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.R
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.components.ArtistProfileVideo
import com.metrolist.android.ui.components.handleItemClick
import com.metrolist.android.ui.menu.AlbumMenu
import com.metrolist.android.ui.menu.ArtistMenu
import com.metrolist.android.ui.menu.SongMenu
import com.metrolist.android.utils.startActivitySafely
import com.metrolist.android.viewmodels.ArtistViewModel
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.forArtistScreenMenu
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.screens.ArtistScreen
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun ArtistScreenHost(
    artistId: String,
    viewModel: ArtistViewModel =
        koinViewModel(
            key = artistId,
            parameters = { parametersOf(artistId) },
        ),
    onNavigateToAlbum: (String, List<AlbumItem>) -> Unit = { _, _ -> },
    onNavigateToPlaylist: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToPodcast: (String) -> Unit = {},
    onNavigateToBrowse: (String, String?, String) -> Unit = { _, _, _ -> },
    onBackClick: () -> Unit = {},
) {
    val playerConnection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val resources = LocalResources.current
    val uiState by viewModel.uiState.collectAsState()
    val info = uiState.artistInfo
    val sections = uiState.sections
    val sectionBrowseIds = uiState.sectionBrowseIds
    var selectedMenuSong by remember { mutableStateOf<SongItem?>(null) }
    var selectedMenuAlbum by remember { mutableStateOf<AlbumItem?>(null) }
    var showArtistMenu by remember(artistId) { mutableStateOf(false) }
    var isSubscribed by remember(info) { mutableStateOf(info?.isSubscribed == true) }
    val artistSongs =
        remember(sections) {
            sections.values
                .flatten()
                .filterIsInstance<SongItem>()
                .distinctBy { it.id }
        }
    val displayArtist =
        info?.let { artist ->
            val useAppleMusicImage = Settings.shared.enableAppleMusicArtistImages
            val appleMusicImage = uiState.appleMusicArtworkUrl
            val showYouTubeImage = !useAppleMusicImage || (uiState.isAppleMusicImageLookupComplete && appleMusicImage == null)
            artist.copy(
                banner = appleMusicImage ?: artist.banner.takeIf { showYouTubeImage },
                thumbnail = appleMusicImage ?: artist.thumbnail.takeIf { showYouTubeImage },
                monthlyListeners = artist.monthlyListeners?.takeIf(String::isNotBlank) ?: uiState.lastFmListeners,
            )
        }
    LaunchedEffect(
        info?.title,
        Settings.shared.enableAppleMusicArtistImages,
        Settings.shared.enableAppleMusicArtistVideos,
        Settings.shared.appleMusicArtistVideoResolution,
        Settings.shared.lastResolvedContentCountry,
        Settings.shared.lastResolvedContentLanguage,
    ) {
        viewModel.refreshAppleMusicArtwork()
    }

    fun refresh() = viewModel.refresh {}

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

    BackHandler(onBack = onBackClick)

    ArtistScreen(
        artist = displayArtist,
        sections = sections,
        sectionBrowseIds = sectionBrowseIds,
        isLoading = uiState.isLoading,
        errorMessage = uiState.errorMessage,
        onRefresh = ::refresh,
        onItemClick = { item ->
            handleItemClick(
                item,
                { onNavigateToAlbum(it, emptyList()) },
                onNavigateToArtist,
                onNavigateToPlaylist,
                onNavigateToPodcast,
                playerConnection,
                scope,
            )
        },
        onItemLongClick = { item ->
            when (item) {
                is SongItem -> selectedMenuSong = item
                is AlbumItem -> selectedMenuAlbum = item
                else -> Unit
            }
        },
        onSectionClick = onNavigateToBrowse,
        onPlayItem = { item ->
            if (item is AlbumItem) {
                scope.launch {
                    GlobalYouTubeRepository.instance.getAlbum(item.id)?.songs?.takeIf { it.isNotEmpty() }?.let {
                        playerConnection?.playQueue(it, 0, item.title, finite = true)
                    }
                }
            }
        },
        isSongLiked = { songId -> SongLikeState.likedSongs.any { it.id == songId } },
        onLikeSong = { SongLikeState.toggleLike(it) },
        onBackClick = onBackClick,
        onMenuClick = { showArtistMenu = true },
        onShuffleClick = {
            displayArtist?.let { artist ->
                if (artistSongs.isNotEmpty()) playerConnection?.playQueue(artistSongs.shuffled(), 0, artist.title)
            }
        },
        onMixClick = {
            displayArtist?.let { artist ->
                scope.launch {
                    GlobalYouTubeRepository.instance.startArtistRadio(artist.id).takeIf { it.isNotEmpty() }?.let {
                        playerConnection?.playQueue(it, 0, artist.title)
                    }
                }
            }
        },
        onRefreshClick = if (LocalIsTv.current) ::refresh else null,
        isSubscribed = isSubscribed,
        showSubscribe = true,
        onSubscribeClick = {
            displayArtist?.let { artist ->
                isSubscribed = !isSubscribed
                viewModel.subscribe(artist.id, isSubscribed)
            }
        },
        onUnblockClick = { displayArtist?.let { BlockedContent.unblockArtist(it.id) } },
        showMonthlyListeners = Settings.shared.showMonthlyListeners,
        showSubscriberCount = Settings.shared.showArtistSubscriberCount,
        description = displayArtist?.description?.takeIf(String::isNotBlank) ?: uiState.lastFmBio,
        contentPadding = PaddingValues(bottom = LocalMiniPlayerBottomInset.current),
        headerVideoLayer =
            uiState.appleMusicVideoUrl?.let { url ->
                { modifier -> ArtistProfileVideo(url, modifier) }
            },
        overlay = {
            if (showArtistMenu && displayArtist != null) {
                ArtistMenu(
                    artist = displayArtist.forArtistScreenMenu(),
                    onDismiss = { showArtistMenu = false },
                    onShuffle = {
                        if (artistSongs.isNotEmpty()) {
                            playerConnection?.playQueue(artistSongs.shuffled(), 0, displayArtist.title)
                        }
                    },
                    onShare = {
                        val chooser =
                            Intent
                                .createChooser(
                                    Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "https://music.youtube.com/channel/$artistId")
                                    },
                                    resources.getString(R.string.share_artist),
                                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                        context.startActivitySafely(chooser)
                    },
                )
            }
            selectedMenuAlbum?.let { album ->
                AlbumMenu(
                    album = album,
                    onDismiss = { selectedMenuAlbum = null },
                    onPlay = {
                        withAlbumSongs(album) { playerConnection?.playQueue(it, queueTitle = album.title, finite = true) }
                    },
                    onShuffle = {
                        withAlbumSongs(album) {
                            playerConnection?.playQueue(it.shuffled(), queueTitle = album.title, finite = true)
                        }
                    },
                    onShare = {
                        val chooser =
                            Intent
                                .createChooser(
                                    Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "https://music.youtube.com/browse/${album.id}")
                                    },
                                    resources.getString(R.string.share_album),
                                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                        context.startActivitySafely(chooser)
                    },
                    onPlayNext = {
                        withAlbumSongs(album) { songs ->
                            songs.asReversed().forEach { playerConnection?.addToQueue(it, playNext = true) }
                        }
                    },
                    onAddToQueue = {
                        withAlbumSongs(album) { songs -> songs.forEach { playerConnection?.addToQueue(it) } }
                    },
                    onGoToArtist =
                        album.artists
                            .firstOrNull()
                            ?.id
                            ?.let { id -> { onNavigateToArtist(id) } },
                )
            }
            selectedMenuSong?.let { song ->
                SongMenu(
                    song = song,
                    isLiked = SongLikeState.isLiked(song.id),
                    onDismiss = { selectedMenuSong = null },
                    onPlayNext = { playerConnection?.addToQueue(song, true) },
                    onAddToQueue = { playerConnection?.addToQueue(song) },
                    onLike = { SongLikeState.toggleLike(song) },
                    onShare = {
                        val chooser =
                            Intent
                                .createChooser(
                                    Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "https://music.youtube.com/watch?v=${song.id}")
                                    },
                                    resources.getString(R.string.share_song),
                                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                        context.startActivitySafely(chooser)
                    },
                    onGoToAlbum = { song.album?.id?.let { onNavigateToAlbum(it, emptyList()) } },
                    onGoToArtist = onNavigateToArtist,
                )
            }
        },
    )
}
