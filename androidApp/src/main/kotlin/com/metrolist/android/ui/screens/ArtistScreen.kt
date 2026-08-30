@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.metrolist.android.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.metrolist.android.LocalIsTv
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.R
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.components.handleItemClick
import com.metrolist.android.ui.menu.SongMenu
import com.metrolist.android.utils.startActivitySafely
import com.metrolist.android.viewmodels.ArtistViewModel
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.screens.ArtistContent
import com.metrolist.shared.ui.screens.ArtistScreenLayout
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun ArtistScreen(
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
    onNavigateToAboutArtist: (String, String) -> Unit = { _, _ -> },
    onBackClick: () -> Unit = {},
) {
    val playerConnection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val resources = LocalResources.current
    val info by viewModel.artistInfo
    val sections by viewModel.sections
    val sectionBrowseIds by viewModel.sectionBrowseIds
    val lastFmBio by viewModel.lastFmBio
    val lastFmPhotoUrl by viewModel.lastFmPhotoUrl
    val lastFmListeners by viewModel.lastFmListeners
    var selectedMenuSong by remember { mutableStateOf<SongItem?>(null) }
    var isSubscribed by remember(info) { mutableStateOf(info?.isSubscribed == true) }
    val artistSongs =
        remember(sections) {
            sections.values
                .flatten()
                .filterIsInstance<SongItem>()
                .distinctBy { it.id }
        }

    fun refresh() = viewModel.refresh {}

    BackHandler(onBack = onBackClick)

    Box(Modifier.fillMaxSize()) {
        ArtistScreenLayout(
            isLoading = viewModel.isLoading.value,
            hasContent = info != null,
            errorMessage = viewModel.errorMessage.value,
            onRefresh = ::refresh,
            onBackClick = onBackClick,
        ) {
            val artist = info ?: return@ArtistScreenLayout
            val displayArtist =
                artist.copy(
                    monthlyListeners = artist.monthlyListeners?.takeIf(String::isNotBlank) ?: lastFmListeners,
                )
            ArtistContent(
                artist = displayArtist,
                sections = sections,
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
                onItemLongClick = { if (it is SongItem) selectedMenuSong = it },
                onViewAllClick = { title ->
                    sectionBrowseIds[title]?.let { (browseId, params) ->
                        browseId?.let { onNavigateToBrowse(it, params, title) }
                    }
                },
                onPlayItem = { item ->
                    if (item is AlbumItem) {
                        scope.launch {
                            GlobalYouTubeRepository.instance.getAlbum(item.id)?.songs?.takeIf { it.isNotEmpty() }?.let {
                                playerConnection?.playQueue(it, 0, item.title)
                            }
                        }
                    }
                },
                onBackClick = onBackClick,
                onMenuClick = {},
                onShareClick = {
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
                onShuffleClick = {
                    if (artistSongs.isNotEmpty()) playerConnection?.playQueue(artistSongs.shuffled(), 0, artist.title)
                },
                onMixClick = {
                    scope.launch {
                        GlobalYouTubeRepository.instance.startArtistRadio(artist.id).takeIf { it.isNotEmpty() }?.let {
                            playerConnection?.playQueue(it, 0, artist.title)
                        }
                    }
                },
                onRefreshClick = if (LocalIsTv.current) ::refresh else null,
                viewAllSectionTitles = sectionBrowseIds.filterValues { it.first != null }.keys,
                isSubscribed = isSubscribed,
                showSubscribe = true,
                onSubscribeClick = {
                    isSubscribed = !isSubscribed
                    viewModel.subscribe(artist.id, isSubscribed)
                },
                showMonthlyListeners = Settings.shared.showMonthlyListeners,
                showSubscriberCount = Settings.shared.showArtistSubscriberCount,
                description = artist.description?.takeIf(String::isNotBlank) ?: lastFmBio,
                aboutImageUrl = lastFmPhotoUrl ?: artist.banner ?: artist.thumbnail,
                onAboutClick = { onNavigateToAboutArtist(artist.id, artist.title) },
                contentPadding = PaddingValues(bottom = LocalMiniPlayerBottomInset.current),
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
                onGoToArtist = {
                    song.artists
                        .firstOrNull()
                        ?.id
                        ?.let(onNavigateToArtist)
                },
            )
        }
    }
}
