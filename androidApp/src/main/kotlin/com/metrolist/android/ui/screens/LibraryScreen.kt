/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */
package com.metrolist.android.ui

import android.content.res.Configuration
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalIsTv
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.R
import com.metrolist.android.constants.NavigationBarHeight
import com.metrolist.android.extensions.isInternetConnected
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.components.handleItemClick
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.ui.component.NewMenuItem
import com.metrolist.android.ui.menu.AlbumMenu
import com.metrolist.android.ui.menu.ArtistMenu
import com.metrolist.android.ui.menu.PlaylistMenu
import com.metrolist.android.viewmodels.LibraryViewModel
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.HiddenLibraryItem
import com.metrolist.shared.settings.HiddenLibraryItems
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.screens.LibraryAutoPlaylist
import com.metrolist.shared.ui.screens.LibraryContent
import com.metrolist.shared.ui.screens.LibraryFilter
import com.metrolist.shared.ui.screens.LibrarySortType
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToPlaylist: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToPodcast: (String) -> Unit = {},
    onNavigateToAutoPlaylist: ((String) -> Unit)? = null,
    viewModel: LibraryViewModel = koinViewModel(),
) {
    val playerConnection = LocalPlayerConnection.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsState()
    var selectedFilter by remember { mutableStateOf<LibraryFilter?>(null) }
    var isGridView by remember { mutableStateOf(Settings.shared.libraryGridView) }
    var sortType by remember { mutableStateOf(LibrarySortType.RECENTLY_ADDED) }
    var hiddenItemVersion by remember { mutableStateOf(0) }
    var menuItem by remember { mutableStateOf<Pair<HiddenLibraryItem, YTItem?>?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var createName by remember { mutableStateOf("") }
    var playlistToRename by remember { mutableStateOf<PlaylistItem?>(null) }
    var renameName by remember { mutableStateOf("") }
    var playlistToDelete by remember { mutableStateOf<PlaylistItem?>(null) }
    var networkAvailable by remember { mutableStateOf(context.isInternetConnected()) }
    var observedOffline by remember { mutableStateOf(!networkAvailable) }
    val hiddenItemKeys = remember(hiddenItemVersion) { HiddenLibraryItems.keys() }
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val miniPlayerInset = LocalMiniPlayerBottomInset.current
    val systemNavigationInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomInset = when {
        miniPlayerInset > 0.dp -> miniPlayerInset
        isLandscape -> systemNavigationInset
        else -> systemNavigationInset + NavigationBarHeight
    }
    val topPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 64.dp
    val autoPlaylists = remember {
        buildList {
            if (Settings.shared.showLikedPlaylist) add(LibraryAutoPlaylist("liked", "Liked", "Favorite songs", MetrolistIcons.Rounded.FavoriteBorder))
            if (Settings.shared.showDownloadedPlaylist) add(LibraryAutoPlaylist("downloaded", "Downloaded", "Offline songs", MetrolistIcons.Outlined.Download))
            if (Settings.shared.showTopPlaylist) add(LibraryAutoPlaylist("top50", "My top 100", "Your top songs", MetrolistIcons.AutoMirrored.Outlined.TrendingUp))
            if (Settings.shared.showCachedPlaylist) add(LibraryAutoPlaylist("cached", "Cached", "Cached songs", MetrolistIcons.Outlined.Cached))
            if (Settings.shared.showUploadedPlaylist) add(LibraryAutoPlaylist("uploaded", "Uploaded", "Your uploaded songs", MetrolistIcons.Outlined.CloudUpload))
        }
    }

    DisposableEffect(context) {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val mainHandler = Handler(Looper.getMainLooper())
        fun publishCurrentState() {
            mainHandler.post { networkAvailable = context.isInternetConnected() }
        }
        val callback =
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) = publishCurrentState()

                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) = publishCurrentState()

                override fun onLost(network: Network) = publishCurrentState()
            }
        connectivityManager.registerDefaultNetworkCallback(callback)
        onDispose {
            connectivityManager.unregisterNetworkCallback(callback)
            mainHandler.removeCallbacksAndMessages(null)
        }
    }

    LaunchedEffect(networkAvailable) {
        if (!networkAvailable) {
            observedOffline = true
        } else if (observedOffline) {
            observedOffline = false
            viewModel.refresh(force = true)
        }
    }

    val content: @Composable () -> Unit = {
        LibraryContent(
            items = uiState.items,
            autoPlaylists = autoPlaylists,
            hiddenItemKeys = hiddenItemKeys,
            isLoading = uiState.isLoading,
            isGridView = isGridView,
            selectedFilter = selectedFilter,
            sortType = sortType,
            topPadding = topPadding,
            compactGrid = !isLandscape,
            onFilterChange = { selectedFilter = it },
            onGridViewChange = { isGridView = it; Settings.shared.libraryGridView = it },
            onSortTypeChange = { sortType = it },
            onItemClick = { item ->
                handleItemClick(item, onNavigateToAlbum, onNavigateToArtist, onNavigateToPlaylist, onNavigateToPodcast, playerConnection, scope)
            },
            onAutoPlaylistClick = { onNavigateToAutoPlaylist?.invoke(it) },
             itemContainer = { hiddenItem, item, onClick, itemContent ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                        .combinedClickable(
                            onClick = onClick,
                             onLongClick = { menuItem = hiddenItem to item },
                        ),
                ) {
                    itemContent()
                }
            },
            onCreatePlaylist = if (viewModel.canManagePlaylists) ({ showCreateDialog = true }) else null,
            bottomPadding = bottomInset,
        )
    }

    menuItem?.let { (hiddenItem, item) ->
        val hideFromLibrary = {
            HiddenLibraryItems.hide(hiddenItem)
            hiddenItemVersion++
            Unit
        }
        when (item) {
            is AlbumItem -> AlbumMenu(
                album = item,
                onDismiss = { menuItem = null },
                onHideFromLibrary = hideFromLibrary,
            )
            is ArtistItem -> ArtistMenu(
                artist = item,
                onDismiss = { menuItem = null },
                onHideFromLibrary = hideFromLibrary,
            )
            is PlaylistItem -> PlaylistMenu(
                playlist = item,
                onDismiss = { menuItem = null },
                onRename = item.takeIf { it.isEditable }?.let { playlist ->
                    { renameName = playlist.title; playlistToRename = playlist }
                },
                onDelete = item.takeIf { it.isEditable }?.let { playlist ->
                    { playlistToDelete = playlist }
                },
                onHideFromLibrary = hideFromLibrary,
            )
            else -> AdaptiveModalBottomSheet(onDismissRequest = { menuItem = null }) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 24.dp)) {
                    NewMenuItem(
                        headlineContent = { Text(stringResource(R.string.hide_from_library)) },
                        leadingContent = { Icon(MetrolistIcons.Filled.VisibilityOff, contentDescription = null) },
                        onClick = {
                            hideFromLibrary()
                            menuItem = null
                        },
                    )
                }
            }
        }
    }

    if (isLandscape) {
        Box(Modifier.fillMaxSize()) { content() }
    } else {
        val refreshState = rememberPullToRefreshState()
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = { if (networkAvailable) viewModel.refresh() },
            state = refreshState,
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = refreshState,
                    isRefreshing = uiState.isRefreshing,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = topPadding),
                )
            },
            modifier = Modifier.fillMaxSize(),
        ) { content() }
    }

    if (showCreateDialog) {
        PlaylistNameDialog(stringResource(R.string.create_playlist), createName, { createName = it }, { showCreateDialog = false }) {
            val name = createName
            showCreateDialog = false
            createName = ""
            viewModel.createPlaylist(name) { it.onSuccess(onNavigateToPlaylist) }
        }
    }
    playlistToRename?.let { playlist ->
        PlaylistNameDialog("Rename playlist", renameName, { renameName = it }, { playlistToRename = null }) {
            viewModel.renamePlaylist(playlist, renameName) {}
            playlistToRename = null
        }
    }
    playlistToDelete?.let { playlist ->
        AlertDialog(
            onDismissRequest = { playlistToDelete = null },
            title = { Text("Delete playlist?") },
            text = { Text("This removes ${playlist.title} from YouTube Music.") },
            confirmButton = { TextButton(onClick = { viewModel.deletePlaylist(playlist) {}; playlistToDelete = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { playlistToDelete = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun PlaylistNameDialog(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value, onValueChange, label = { Text(stringResource(R.string.playlist_name)) }, singleLine = true) },
        confirmButton = { TextButton(enabled = value.isNotBlank(), onClick = onConfirm) { Text(if (title.startsWith("Rename")) "Rename" else stringResource(R.string.create_playlist)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
