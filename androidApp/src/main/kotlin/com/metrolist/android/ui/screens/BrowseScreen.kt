package com.metrolist.android.ui.screens

import android.content.Intent
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import com.metrolist.android.utils.startActivitySafely
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.icons.MetrolistIcons

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BrowseScreen(
    browseId: String,
    params: String? = null,
    title: String? = null,
    onBackClick: () -> Unit = {},
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToPlaylist: (String) -> Unit = {},
    onNavigateToPodcast: (String) -> Unit = {},
    onNavigateToBrowse: (String, String?, String) -> Unit = { _, _, _ -> },
) {
    var pageTitle by remember(browseId, params, title) { mutableStateOf(title) }
    var sections by remember(browseId, params) { mutableStateOf<List<HomeSection>>(emptyList()) }
    var continuation by remember(browseId, params) { mutableStateOf<String?>(null) }
    var isLoading by remember(browseId, params) { mutableStateOf(true) }
    var isLoadingMore by remember(browseId, params) { mutableStateOf(false) }
    var selectedMenuSong by remember { mutableStateOf<SongItem?>(null) }

    val playerConnection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()
    val miniPlayerInset = LocalMiniPlayerBottomInset.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    LaunchedEffect(browseId, params, title) {
        isLoading = true
        val page = GlobalYouTubeRepository.instance.getBrowsePageData(browseId, params, title)
        pageTitle = page.title ?: title ?: pageTitle
        sections = BlockedContent.filterSections(page.sections)
        continuation = page.continuation
        isLoading = false
    }

    LaunchedEffect(continuation) {
        snapshotFlow {
            gridState.layoutInfo.visibleItemsInfo
                .lastOrNull()
                ?.index
        }.collect { lastVisibleIndex ->
            val token = continuation ?: return@collect
            val total = gridState.layoutInfo.totalItemsCount
            if (!isLoadingMore && lastVisibleIndex != null && lastVisibleIndex >= total - 6) {
                isLoadingMore = true
                val (newSections, next) =
                    GlobalYouTubeRepository.instance.getHomeSectionsContinuation(
                        token,
                        isPersonal = true,
                    )
                sections = sections + BlockedContent.filterSections(newSections)
                continuation = next
                isLoadingMore = false
            }
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(
                        text = pageTitle ?: stringResource(R.string.browse),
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
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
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
            state = gridState,
            modifier = Modifier.fillMaxSize().focusGroup().focusRestorer(),
            contentPadding =
                PaddingValues(
                    top = paddingValues.calculateTopPadding() + 16.dp,
                    start = 16.dp,
                    end = 16.dp,
                    bottom = miniPlayerInset + 16.dp,
                ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isLoading) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        ContainedLoadingIndicator()
                    }
                }
            } else if (sections.all { it.items.isEmpty() }) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.nothing_to_show),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                sections.forEachIndexed { sectionIndex, section ->
                    if (sections.size > 1) {
                        item(
                            key = "section_${sectionIndex}_title",
                            span = { GridItemSpan(maxLineSpan) },
                        ) {
                            Text(
                                text = section.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = if (sectionIndex == 0) 0.dp else 12.dp),
                            )
                        }
                    }

                    itemsIndexed(
                        items = section.items,
                        key = { index, item -> "${sectionIndex}_${item.id}_${item.title}_$index" },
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

                if (isLoadingMore) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            ContainedLoadingIndicator()
                        }
                    }
                }
            }
        }
    }

    val context = LocalContext.current
    val resources = LocalResources.current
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
