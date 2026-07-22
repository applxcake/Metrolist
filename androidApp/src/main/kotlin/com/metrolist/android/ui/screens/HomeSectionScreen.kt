package com.metrolist.android.ui.screens

import android.content.Intent
import android.content.res.Resources
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.R
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.components.YtGridItem
import com.metrolist.android.ui.components.handleItemClick
import com.metrolist.android.ui.menu.SongMenu
import com.metrolist.android.ui.tv.tvFocusHighlight
import com.metrolist.android.ui.utils.playQueue
import com.metrolist.android.utils.startActivitySafely
import com.metrolist.android.viewmodels.HomeViewModel
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.viewmodels.HomeViewModel.HomeUiState
import com.metrolist.shared.viewmodels.UserPlaylist
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeSectionScreen(
    sectionKey: String,
    title: String,
    onBackClick: () -> Unit = {},
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToPlaylist: (String) -> Unit = {},
    onNavigateToPodcast: (String) -> Unit = {},
    onNavigateToBrowse: (String, String?, String) -> Unit = { _, _, _ -> },
    viewModel: HomeViewModel = koinViewModel<HomeViewModel>(),
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val uiState by viewModel.uiState.collectAsState()
    val items =
        remember(uiState, sectionKey, title, resources) {
            uiState.itemsForSection(sectionKey, title, resources)
        }
    val songs = remember(items) { items.filterIsInstance<SongItem>() }
    val showSongActions = songs.isNotEmpty() && songs.size == items.size
    val playerConnection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()
    val miniPlayerInset = LocalMiniPlayerBottomInset.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var selectedMenuSong by remember { mutableStateOf<SongItem?>(null) }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(
                        text = title,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    FilledTonalIconButton(
                        onClick = onBackClick,
                        modifier = Modifier.tvFocusHighlight(RoundedCornerShape(50)),
                        colors =
                            IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f),
                            ),
                    ) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back_button_desc))
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        scrolledContainerColor = MaterialTheme.colorScheme.surface,
                    ),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { paddingValues ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 140.dp),
            modifier = Modifier.fillMaxSize().focusGroup().focusRestorer(),
            contentPadding =
                PaddingValues(
                    top = paddingValues.calculateTopPadding() + if (showSongActions) 16.dp else 0.dp,
                    start = 16.dp,
                    end = 16.dp,
                    bottom = miniPlayerInset + 16.dp,
                ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (showSongActions) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    HomeSectionActions(
                        onPlayAll = { playQueue(songs, 0, playerConnection, queueTitle = title) },
                        onShuffle = { playQueue(songs.shuffled(), 0, playerConnection, queueTitle = title) },
                    )
                }
            }

            when {
                uiState.isLoading && items.isEmpty() -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            ContainedLoadingIndicator()
                        }
                    }
                }

                items.isEmpty() -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.nothing_to_show),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                else -> {
                    itemsIndexed(
                        items = items,
                        key = { index, item -> "${item.id}_${item.title}_$index" },
                    ) { _, item ->
                        YtGridItem(
                            item = item,
                            onClick = {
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
                            modifier = Modifier.fillMaxWidth().tvFocusHighlight(),
                            imageShape = RoundedCornerShape(12.dp),
                            fillWidth = true,
                            onShowMenu = { selectedMenuSong = it },
                        )
                    }
                }
            }
        }
    }

    selectedMenuSong?.let { song ->
        SongMenu(
            song = song,
            isLiked = false,
            onDismiss = { selectedMenuSong = null },
            onPlayNext = {
                playerConnection?.addToQueue(song, playNext = true)
                selectedMenuSong = null
            },
            onAddToQueue = {
                playerConnection?.addToQueue(song)
                selectedMenuSong = null
            },
            onShare = {
                val shareIntent =
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "https://music.youtube.com/watch?v=${song.id}")
                    }
                val chooser = Intent.createChooser(shareIntent, resources.getString(R.string.share_song))
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivitySafely(chooser)
                selectedMenuSong = null
            },
            onGoToAlbum = {
                song.album?.id?.let { onNavigateToAlbum(it) }
                selectedMenuSong = null
            },
            onGoToArtist = {
                song.artists
                    .firstOrNull()
                    ?.id
                    ?.let { onNavigateToArtist(it) }
                selectedMenuSong = null
            },
        )
    }
}

@Composable
private fun HomeSectionActions(
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onPlayAll,
                modifier = Modifier.weight(1f).tvFocusHighlight(),
            ) {
                Icon(MetrolistIcons.Default.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.play))
            }
            FilledTonalButton(
                onClick = onShuffle,
                modifier = Modifier.weight(1f).tvFocusHighlight(),
            ) {
                Icon(MetrolistIcons.Default.Shuffle, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.shuffle))
            }
        }

        HorizontalDivider(Modifier.padding(top = 18.dp))
    }
}

private fun HomeUiState.itemsForSection(
    sectionKey: String,
    title: String,
    resources: Resources,
): List<YTItem> =
    when (sectionKey) {
        "keep_listening" -> {
            keepListening
        }

        "user_playlists" -> {
            userPlaylists.toPlaylistItems(resources)
        }

        "new_releases" -> {
            newReleases
        }

        "podcasts" -> {
            podcasts
        }

        "recap" -> {
            recapPlaylists
        }

        "trending" -> {
            trending
        }

        "community" -> {
            communityPlaylist
        }

        else -> {
            when {
                sectionKey.startsWith("similar:") -> {
                    sectionKey
                        .removePrefix("similar:")
                        .toIntOrNull()
                        ?.let { similarRecommendations.getOrNull(it) }
                        ?.items
                        ?: emptyList()
                }

                else -> {
                    val sectionIndex = sectionKey.removePrefix("section:").toIntOrNull()
                    sectionIndex
                        ?.let { sections.getOrNull(it) }
                        ?.takeIf { it.title == title }
                        ?.items
                        ?: sections.firstOrNull { it.title == title }?.items
                        ?: emptyList()
                }
            }
        }
    }

private fun List<UserPlaylist>.toPlaylistItems(resources: Resources): List<PlaylistItem> =
    distinctBy { it.id }.map { item ->
        val subtitle =
            when {
                item.isAutoPlaylist -> {
                    resources.getString(R.string.auto_playlist) +
                        item.songCount
                            ?.let {
                                " \u00B7 " + resources.getQuantityString(R.plurals.n_track, it, it)
                            }.orEmpty()
                }

                item.author != null -> {
                    item.author +
                        item.songCount
                            ?.let {
                                " \u00B7 " + resources.getQuantityString(R.plurals.n_track, it, it)
                            }.orEmpty()
                }

                else -> {
                    item.songCount?.let { resources.getQuantityString(R.plurals.n_track, it, it) }.orEmpty()
                }
            }
        val thumbnail =
            item.thumbnailUrl ?: when (item.name) {
                "Liked Music" -> "https://music.youtube.com/placeholder/liked_music"
                else -> null
            }

        PlaylistItem(
            title = item.name,
            thumbnail = thumbnail,
            id = item.id,
            author = subtitle,
            songCount = item.songCount?.toString(),
        )
    }
