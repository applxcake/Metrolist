package com.metrolist.music.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.metrolist.music.R
import com.metrolist.music.playback.PlayerConnection
import com.metrolist.music.ui.utils.playSong
import com.metrolist.music.viewmodels.CommunityPlaylistItem
import com.metrolist.music.viewmodels.DailyDiscoverItem
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.Chip
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import kotlinx.coroutines.CoroutineScope

val ListItemHeight = 64.dp
val ThumbnailCornerRadius = 8.dp

fun handleItemClick(
    item: YTItem,
    onNavigateToAlbum: (String) -> Unit,
    onNavigateToArtist: (String) -> Unit,
    onNavigateToPlaylist: (String) -> Unit,
    onNavigateToPodcast: (String) -> Unit,
    playerConnection: PlayerConnection?,
    scope: CoroutineScope
) {
    when (item) {
        is SongItem -> {
            playSong(item, playerConnection, scope)
        }

        is AlbumItem -> {
            onNavigateToAlbum(item.id)
        }

        is ArtistItem -> {
            onNavigateToArtist(item.id)
        }

        is PlaylistItem -> {
            onNavigateToPlaylist(item.id)
        }

        is PodcastItem -> {
            onNavigateToPodcast(item.id)
        }

        is EpisodeItem -> {
            onNavigateToPodcast(item.id)
        }
    }
}
@Composable
fun ChipsRow(
    chips: List<Chip>,
    currentValue: Chip?,
    onValueUpdate: (Chip?) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FilterChip(
                selected = currentValue == null,
                onClick = { onValueUpdate(null) },
                label = { Text("All") },
                leadingIcon =
                    if (currentValue == null) {
                        { Icon(Icons.Default.Check, null, Modifier.size(18.dp)) }
                    } else {
                        null
                    },
            )
        }
        itemsIndexed(chips) { _, chip ->
            FilterChip(
                selected = currentValue == chip,
                onClick = { onValueUpdate(if (currentValue == chip) null else chip) },
                label = { Text(chip.title) },
                leadingIcon =
                    if (currentValue == chip) {
                        { Icon(Icons.Default.Check, null, Modifier.size(18.dp)) }
                    } else {
                        null
                    },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SectionTitle(
    title: String,
    label: String? = null,
    thumbnailUrl: String? = null,
    isArtistEndpoint: Boolean = false,
    onClick: (() -> Unit)? = null,
    onPlayAllClick: (() -> Unit)? = null,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(enabled = onClick != null, onClick = onClick ?: {})
                .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (thumbnailUrl != null) {
            AsyncImage(
                model = thumbnailUrl,
                contentDescription = null,
                modifier =
                    Modifier
                        .size(32.dp)
                        .clip(
                            if (isArtistEndpoint) {
                                CircleShape
                            } else {
                                RoundedCornerShape(
                                    ThumbnailCornerRadius,
                                )
                            },
                        ),
                contentScale = ContentScale.Crop,
            )
            Spacer(modifier = Modifier.width(8.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            if (label != null) {
                Text(
                    text = label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = title,
                style = MaterialTheme.typography.headlineLargeEmphasized,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (onPlayAllClick != null) {
            IconButton(onClick = onPlayAllClick) {
                Icon(
                    Icons.Default.PlayArrow,
                    contentDescription = "Play all",
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SpeedDialGrid(
    items: List<YTItem>,
    playerConnection: PlayerConnection?,
    scope: CoroutineScope,
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToPlaylist: (String) -> Unit = {},
    onNavigateToPodcast: (String) -> Unit = {},
) {
    val pagerState = rememberPagerState(pageCount = { (items.size + 8) / 9 })

    Column {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 12.dp),
            pageSpacing = 16.dp,
        ) { page ->
            val pageStartIndex = page * 9
            val pageItems = items.drop(pageStartIndex).take(9)

            LazyHorizontalGrid(
                modifier = Modifier.height(364.dp),
                rows = GridCells.Fixed(3),
            ) {
                items(pageItems.size) { count ->
                    if (count == 8 && page == 0) {
                        Dice(
                            items, modifier =
                                Modifier
                                    .weight(1f)
                                    .width(120.dp)
                                    .padding(4.dp),
                            playerConnection = playerConnection,
                            scope = scope,
                            onNavigateToAlbum = onNavigateToAlbum,
                            onNavigateToArtist = onNavigateToArtist,
                            onNavigateToPlaylist = onNavigateToPlaylist,
                            onNavigateToPodcast = onNavigateToPodcast,
                        )
                    } else {
                        SpeedDialGridItem(
                            item = pageItems[count],
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .width(120.dp)
                                    .padding(4.dp),
                            playerConnection = playerConnection,
                            scope = scope,
                            onNavigateToAlbum = onNavigateToAlbum,
                            onNavigateToArtist = onNavigateToArtist,
                            onNavigateToPlaylist = onNavigateToPlaylist,
                            onNavigateToPodcast = onNavigateToPodcast,
                        )
                    }
                }
            }
        }

        if (pagerState.pageCount > 1) {
            Row(
                modifier =
                    Modifier
                        .height(24.dp)
                        .fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(pagerState.pageCount) { iteration ->
                    val color =
                        if (pagerState.currentPage ==
                            iteration
                        ) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                alpha = 0.5f,
                            )
                        }
                    Box(
                        modifier =
                            Modifier
                                .padding(4.dp)
                                .clip(CircleShape)
                                .background(color)
                                .size(8.dp),
                    )
                }
            }
        }

    }
}

@Composable
fun SpeedDialGridItem(
    item: YTItem,
    modifier: Modifier = Modifier,
    playerConnection: PlayerConnection?,
    scope: CoroutineScope,
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToPlaylist: (String) -> Unit = {},
    onNavigateToPodcast: (String) -> Unit = {},
) {
    val shape =
        when (item) {
            is ArtistItem -> CircleShape
            is PodcastItem -> CircleShape
            else -> RoundedCornerShape(ThumbnailCornerRadius)
        }
    Box(
        modifier =
            modifier
                .aspectRatio(1f)
                .clip(shape)
                .clickable {
                    handleItemClick(
                        item,
                        onNavigateToAlbum,
                        onNavigateToArtist,
                        onNavigateToPlaylist,
                        onNavigateToPodcast,
                        playerConnection,
                        scope
                    )
                },
    ) {
        if (item.thumbnail != null) {
            AsyncImage(
                model = item.thumbnail,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors =
                                listOf(
                                    Color.Black.copy(alpha = 0.3f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.7f),
                                ),
                        ),
                    ),
        )

        Text(
            text = item.title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp),
        )
    }
}

@Composable
fun Dice(
    items: List<YTItem>,
    modifier: Modifier = Modifier,
    playerConnection: PlayerConnection?,
    scope: CoroutineScope,
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToPlaylist: (String) -> Unit = {},
    onNavigateToPodcast: (String) -> Unit = {},
) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(ThumbnailCornerRadius))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .clickable {
                val randomItem = items.random()
                handleItemClick(
                    randomItem,
                    onNavigateToAlbum,
                    onNavigateToArtist,
                    onNavigateToPlaylist,
                    onNavigateToPodcast,
                    playerConnection,
                    scope
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.dice),
            modifier = Modifier.size(128.dp),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer
        )
    }
}

@Composable
fun QuickPicksHorizontalGrid(
    songs: List<SongItem>,
    gridState: LazyGridState,
    onPlaySong: (SongItem) -> Unit,
) {
    val rows = 4

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(ListItemHeight * rows),
    ) {
        LazyHorizontalGrid(
            state = gridState,
            rows = GridCells.Fixed(rows),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val distinctSongs = songs.distinctBy { it.id }
            items(
                count = distinctSongs.size,
                key = { distinctSongs[it].id },
            ) { index ->
                QuickPickSongItem(
                    song = distinctSongs[index],
                    onPlaySong = onPlaySong,
                )
            }
        }
    }
}

@Composable
fun QuickPickSongItem(
    song: SongItem,
    onPlaySong: (SongItem) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .width(345.dp)
                .height(ListItemHeight)
                .clip(RoundedCornerShape(8.dp))
                .clickable { onPlaySong(song) }
                .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (song.thumbnail != null) {
            AsyncImage(
                model = song.thumbnail,
                contentDescription = null,
                modifier =
                    Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(ThumbnailCornerRadius)),
                contentScale = ContentScale.Crop,
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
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

        Spacer(modifier = Modifier.weight(1f))

        IconButton(onClick = { /* TODO: figure out how to pop up details screen for this */ }) {
            Icon(Icons.Default.MoreVert, contentDescription = "More options")
        }
    }
}

@Composable
fun ForgottenFavoritesHorizontalGrid(
    songs: List<SongItem>,
    gridState: LazyGridState,
    onPlaySong: (SongItem) -> Unit,
) {
    val rows = minOf(4, songs.size)
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(ListItemHeight * rows),
    ) {
        LazyHorizontalGrid(
            state = gridState,
            rows = GridCells.Fixed(rows),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val distinctSongs = songs.distinctBy { it.id }
            items(
                count = distinctSongs.size,
                key = { distinctSongs[it].id },
            ) { index ->
                QuickPickSongItem(
                    song = distinctSongs[index],
                    onPlaySong = onPlaySong,
                )
            }
        }
    }
}

@Composable
fun DailyDiscoverCarousel(
    items: List<DailyDiscoverItem>,
    onPlaySong: (SongItem) -> Unit,
) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(340.dp)
                .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column {
            items.forEach { item ->
                DailyDiscoverCard(
                    dailyDiscover = item,
                    modifier = Modifier.padding(vertical = 4.dp),
                    onPlaySong = onPlaySong,
                )
            }
        }
    }
}

@Composable
fun DailyDiscoverCard(
    dailyDiscover: DailyDiscoverItem,
    modifier: Modifier = Modifier,
    onPlaySong: (SongItem) -> Unit,
) {
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable { onPlaySong(dailyDiscover.seed) },
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (dailyDiscover.seed.thumbnail != null) {
                AsyncImage(
                    model = dailyDiscover.seed.thumbnail,
                    contentDescription = null,
                    modifier =
                        Modifier
                            .size(80.dp)
                            .clip(RoundedCornerShape(ThumbnailCornerRadius)),
                    contentScale = ContentScale.Crop,
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = dailyDiscover.seed.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Text(
                    text = "Because you liked this",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )

                Spacer(modifier = Modifier.height(8.dp))

                if (dailyDiscover.recommendation.thumbnail != null) {
                    AsyncImage(
                        model = dailyDiscover.recommendation.thumbnail,
                        contentDescription = null,
                        modifier =
                            Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(ThumbnailCornerRadius)),
                        contentScale = ContentScale.Crop,
                    )
                }

                Text(
                    text = dailyDiscover.recommendation.title,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun CommunityPlaylistCard(
    item: CommunityPlaylistItem,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier =
            Modifier
                .width(200.dp)
                .height(240.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            if (item.playlist.thumbnail != null) {
                AsyncImage(
                    model = item.playlist.thumbnail,
                    contentDescription = null,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = item.playlist.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Text(
                text = item.playlist.author ?: "Community Playlist",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun YtGridItem(
    item: YTItem,
    onClick: () -> Unit,
) {
    val shape =
        when (item) {
            is ArtistItem -> CircleShape
            is PodcastItem -> CircleShape
            else -> RoundedCornerShape(ThumbnailCornerRadius)
        }

    Column(
        modifier =
            Modifier
                .width(140.dp)
                .clickable(onClick = onClick),
    ) {
        if (item.thumbnail != null) {
            AsyncImage(
                model = item.thumbnail,
                contentDescription = null,
                modifier =
                    Modifier
                        .size(140.dp)
                        .clip(shape),
                contentScale = ContentScale.Crop,
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = item.title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        val subtitle =
            when (item) {
                is SongItem -> item.artists.joinToString { it.name }
                is AlbumItem -> "Album"
                is ArtistItem -> "Artist"
                is PlaylistItem -> item.author ?: "Playlist"
                is PodcastItem -> "Podcast"
                is EpisodeItem -> "Episode"
            }

        if (subtitle.isNotEmpty()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}