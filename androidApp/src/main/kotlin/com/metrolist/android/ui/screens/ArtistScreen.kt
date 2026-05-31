package com.metrolist.android.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.components.ErrorBox
import com.metrolist.android.ui.components.YtGridItem
import com.metrolist.android.ui.components.handleItemClick
import com.metrolist.android.ui.utils.resize
import com.metrolist.android.viewmodels.ArtistViewModel
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistScreen(
    artistId: String,
    viewModel: ArtistViewModel =
        koinViewModel(
            key = artistId,
            parameters = { parametersOf(artistId) },
        ),
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToPlaylist: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToPodcast: (String) -> Unit = {},
    onBackClick: () -> Unit = {},
) {
    val playerConnection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()
    var isRefreshing by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val lazyListState = rememberLazyListState()
    val info by viewModel.artistInfo

    val transparentAppBar by remember {
        derivedStateOf {
            lazyListState.firstVisibleItemIndex == 0 && lazyListState.firstVisibleItemScrollOffset < 100
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            viewModel.isLoading.value -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    ContainedLoadingIndicator()
                }
            }

            !viewModel.isLoading.value && viewModel.errorMessage.value.isNullOrBlank() -> {
                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = {
                        isRefreshing = true
                        viewModel.refresh { isRefreshing = false }
                    },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyColumn(
                        state = lazyListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = LocalMiniPlayerBottomInset.current),
                    ) {
                        item {
                            ArtistImage(viewModel)
                        }

                        val sections = viewModel.sections.value
                        item {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .offset(y = (-20).dp),
                                shape = RoundedCornerShape(
                                    topStart = 20.dp,
                                    topEnd = 20.dp,
                                    bottomStart = 12.dp,
                                    bottomEnd = 12.dp,
                                ),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp,
                            ) {
                                Column {
                                    ArtistInfo(viewModel)

                                    sections.forEach { (title, items) ->
                                        if (title == "header") return@forEach
                                        SectionContent(
                                            title = title,
                                            items = items,
                                            onItemClick = { item ->
                                                handleItemClick(item, onNavigateToAlbum, onNavigateToArtist, onNavigateToPlaylist, onNavigateToPodcast, playerConnection, scope)
                                            },
                                        )
                                    }

                                    Spacer(Modifier.height(32.dp))
                                }
                            }
                        }
                    }
                }
            }

            !viewModel.errorMessage.value.isNullOrBlank() -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("An error occurred :(")
                    ErrorBox(viewModel.errorMessage.value!!)
                }
            }
        }

        TopAppBar(
            title = {
                if (!transparentAppBar) {
                    Text(
                        text = info?.title ?: "",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            navigationIcon = {
                IconButton(onClick = onBackClick) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                IconButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Artist Link", "https://music.youtube.com/channel/$artistId"))
                        Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
                    },
                ) {
                    Icon(Icons.Default.Link, contentDescription = "Copy link")
                }
            },
            colors = if (transparentAppBar) {
                TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            } else {
                TopAppBarDefaults.topAppBarColors()
            },
        )
    }
}

@Composable
private fun ArtistImage(viewModel: ArtistViewModel) {
    val info by viewModel.artistInfo

     info?.thumbnail?.let { thumb ->
         AsyncImage(
             url = thumb.resize(),
             contentDescription = null,
             modifier = Modifier
                 .fillMaxWidth()
                 .aspectRatio(1f),
             contentScale = ContentScale.Crop,
         )
     } ?: info?.banner?.let { banner ->
         AsyncImage(
             url = banner.resize(),
             contentDescription = null,
             modifier = Modifier
                 .fillMaxWidth()
                 .aspectRatio(1f),
             contentScale = ContentScale.Crop,
         )
     }
}

@Composable
private fun ArtistInfo(viewModel: ArtistViewModel) {
    val infoValue by viewModel.artistInfo
    val info = infoValue
    var subscribeButtonText by remember(info) {
        mutableStateOf(if (info?.isSubscribed == true) "Subscribed" else "Subscribe")
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 16.dp),
    ) {
        Text(
            text = info?.title ?: "Unknown",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        if (info?.subscribers != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${info.subscribers} subscribers",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            OutlinedButton(
                onClick = {
                    val id = info?.id ?: return@OutlinedButton
                    if (info.isSubscribed) {
                        viewModel.subscribe(id, false)
                        subscribeButtonText = "Subscribe"
                    } else {
                        viewModel.subscribe(id, true)
                        subscribeButtonText = "Subscribed"
                    }
                },
                shape = RoundedCornerShape(100.dp),
                modifier = Modifier.height(36.dp),
            ) {
                Text(
                    subscribeButtonText,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilledTonalButton(
                    onClick = { },
                    shape = RoundedCornerShape(100.dp),
                    modifier = Modifier.height(36.dp),
                ) {
                    Icon(
                        Icons.Default.Radio,
                        contentDescription = "Radio",
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Radio",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                FilledTonalButton(
                    onClick = { },
                    shape = RoundedCornerShape(100.dp),
                    modifier = Modifier.height(36.dp),
                ) {
                    Icon(
                        Icons.Default.Shuffle,
                        contentDescription = "Shuffle",
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Shuffle",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SectionContent(
    title: String,
    items: List<YTItem>,
    onItemClick: (YTItem) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        Spacer(Modifier.height(12.dp))

        if (title == "Songs") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items.forEach { item ->
                    if (item is SongItem) {
                        SongListItem(
                            song = item,
                            onClick = { onItemClick(item) },
                        )
                    }
                }
            }
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(items) { item ->
                    YtGridItem(
                        item = item,
                        onClick = { onItemClick(item) },
                        subtitleOverride = when (item) {
                            is ArtistItem -> ""
                            is SongItem -> ""
                            else -> null
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SongListItem(
    song: SongItem,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
         if (song.thumbnail != null) {
             AsyncImage(
                 url = song.thumbnail,
                 contentDescription = null,
                 modifier = Modifier
                     .width(48.dp)
                     .aspectRatio(1f),
                 contentScale = ContentScale.Crop,
             )
         }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song.artists.joinToString { it.name },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
