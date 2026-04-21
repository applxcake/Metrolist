package com.metrolist.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.metrolist.music.constants.AppBarHeight
import com.metrolist.music.playback.LocalPlayerConnection
import com.metrolist.music.playback.PlayerConnection
import com.metrolist.music.ui.components.ErrorBox
import com.metrolist.music.ui.components.SectionTitle
import com.metrolist.music.ui.components.YtGridItem
import com.metrolist.music.ui.components.handleItemClick
import com.metrolist.music.ui.utils.fadingEdge
import com.metrolist.music.ui.utils.resize
import com.metrolist.music.viewmodels.ArtistViewModel
import com.metrolist.shared.api.innertube.InnerTube
import kotlinx.coroutines.CoroutineScope
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ArtistScreen(
    artistId: String,
    viewModel: ArtistViewModel = koinViewModel(
        key = artistId,
        parameters = { parametersOf(artistId) }
    ),
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToPlaylist: (String) -> Unit = {},
    onBackClick: () -> Unit = {},
) {
    val playerConnection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var isRefreshing by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        }
    ) { paddingValues ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                isRefreshing = true
                viewModel.refresh { isRefreshing = false }
            },
            modifier = Modifier
                .fillMaxSize()
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = paddingValues.calculateBottomPadding())
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
            ) {
                when {
                    viewModel.isLoading.value -> {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillParentMaxSize()
                                    .padding(
                                        top = paddingValues.calculateTopPadding(),
                                        start =
                                            paddingValues.calculateStartPadding(
                                                LocalLayoutDirection.current,
                                            ),
                                        end =
                                            paddingValues.calculateEndPadding(
                                                LocalLayoutDirection.current,
                                            )
                                    ),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularWavyProgressIndicator()
                            }
                        }
                    }

                    !viewModel.isLoading.value && viewModel.errorMessage.value.isNullOrBlank() -> {
                        item {
                            ArtistScreenSections(
                                paddingValues,
                                viewModel,
                                onNavigateToAlbum,
                                onNavigateToPlaylist,
                                playerConnection,
                                scope
                            )
                        }
                    }

                    !viewModel.errorMessage.value.isNullOrBlank() -> {
                        item {
                            Column(
                                modifier = Modifier.padding(
                                    top = paddingValues.calculateTopPadding(),
                                    start =
                                        paddingValues.calculateStartPadding(
                                            LocalLayoutDirection.current,
                                        ),
                                    end =
                                        paddingValues.calculateEndPadding(
                                            LocalLayoutDirection.current,
                                        )
                                )
                            ) {
                                Text("An error occurred :(")
                                ErrorBox(viewModel.errorMessage.value!!)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistScreenSections(
    paddingValues: PaddingValues,
    viewModel: ArtistViewModel,
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToPlaylist: (String) -> Unit = {},
    playerConnection: PlayerConnection?,
    scope: CoroutineScope,
) {
    val artistInfo by viewModel.artistInfo
    val songs by viewModel.songs
    val albums by viewModel.albums
    val density = LocalDensity.current
    val headerOffset =
        with(density) {
            -(WindowInsets.systemBars.asPaddingValues()
                .calculateTopPadding() + AppBarHeight).roundToPx()
        }
    var subscribeButtonText by remember { mutableStateOf(if (artistInfo!!.isSubscribed) "Subscribed" else "Subscribe") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                top = paddingValues.calculateTopPadding(),
                start =
                    paddingValues.calculateStartPadding(
                        LocalLayoutDirection.current,
                    ),
                end =
                    paddingValues.calculateEndPadding(
                        LocalLayoutDirection.current,
                    ),
            ),
    ) {
        /* TODO: make the image compatible with larger screens such as tablets */
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .offset {
                        IntOffset(x = 0, y = headerOffset)
                    }
                    .fadingEdge(
                        top = WindowInsets.systemBars.asPaddingValues()
                            .calculateTopPadding() + AppBarHeight,
                    ),
        ) {
            AsyncImage(
                model = artistInfo?.thumbnail!!.resize(1200, 1200),
                contentDescription = null,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .align(Alignment.TopCenter)
            )
        }

        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(
                        top = LocalResources.current.displayMetrics.widthPixels.let { screenWidth ->
                            with(density) {
                                ((screenWidth / 1.2f) - 144).toDp() + 32.dp
                            }
                        },
                        start =
                            paddingValues.calculateStartPadding(
                                LocalLayoutDirection.current,
                            ),
                        end =
                            paddingValues.calculateEndPadding(
                                LocalLayoutDirection.current,
                            ),
                        bottom = paddingValues.calculateBottomPadding()
                    ),
        ) {
            Column(
                modifier = Modifier.padding(start = 16.dp)
            ) {
                Text(
                    text = artistInfo?.title ?: "Unknown",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 32.sp,
                )

                Spacer(Modifier.height(8.dp))

                OutlinedButton(
                    onClick = {
                        if (artistInfo!!.isSubscribed) {
                            viewModel.subscribe(artistInfo!!.id, false)
                            subscribeButtonText = "Subscribe"
                        } else {
                            viewModel.subscribe(artistInfo!!.id, true)
                            subscribeButtonText = "Subscribed"
                        }
                    }
                ) {
                    Text(subscribeButtonText)
                }
            }

            songs.takeIf { it.isNotEmpty() }?.let { songs ->
                SectionTitle(title = "Songs")

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    itemsIndexed(songs) { _, item ->
                        YtGridItem(
                            item = item,
                            onClick = {
                                handleItemClick(
                                    item,
                                    onNavigateToAlbum,
                                    {},
                                    onNavigateToPlaylist,
                                    {},
                                    playerConnection,
                                    scope
                                )
                            },
                        )
                    }
                }
            }

            albums.takeIf { it.isNotEmpty() }?.let { albums ->
                SectionTitle(title = "Albums")

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    itemsIndexed(albums) { _, item ->
                        YtGridItem(
                            item = item,
                            onClick = {
                                handleItemClick(
                                    item,
                                    onNavigateToAlbum,
                                    {},
                                    onNavigateToPlaylist,
                                    {},
                                    playerConnection,
                                    scope
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}
