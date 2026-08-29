package com.metrolist.shared.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.components.AlbumHeader
import com.metrolist.shared.ui.components.ExpandableText
import com.metrolist.shared.ui.components.OtherVersionItem
import com.metrolist.shared.ui.components.SongListItem
import com.metrolist.shared.ui.icons.MetrolistIcons

data class AlbumContentText(
    val play: String,
    val shuffle: String,
    val addToFavorites: String,
    val removeFromFavorites: String,
    val songs: String,
    val otherVersions: String,
    val showMore: String,
    val showLess: String,
)

@Composable
fun AlbumContent(
    album: AlbumItem,
    songs: List<SongItem>,
    text: AlbumContentText,
    isFavorite: Boolean,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onFavorite: () -> Unit,
    onArtistClick: (String) -> Unit,
    onTrackClick: (SongItem, Int) -> Unit,
    onTrackMenuClick: (SongItem) -> Unit,
    onBackClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    currentSongId: String? = null,
    isPlaying: Boolean = false,
    description: String? = null,
    otherVersions: List<AlbumItem> = emptyList(),
    onAlbumClick: (String) -> Unit = {},
    header: @Composable (() -> Unit)? = null,
    trackContainer: @Composable (SongItem, @Composable () -> Unit) -> Unit = { _, content -> content() },
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val isWide = maxWidth >= 960.dp
        val isMedium = maxWidth >= 600.dp && !isWide

        if (isWide) {
            // Desktop Wide Layout: Centered 1400dp content
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(contentPadding),
                contentAlignment = Alignment.TopCenter,
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxHeight()
                            .widthIn(max = 1400.dp)
                            .fillMaxWidth()
                            .padding(24.dp),
                    horizontalArrangement = Arrangement.spacedBy(36.dp),
                ) {
                    // Left Panel: Header
                    Column(
                        modifier = Modifier.width(300.dp),
                        horizontalAlignment = Alignment.Start,
                    ) {
                        if (onBackClick != null) {
                            FilledTonalIconButton(
                                onClick = onBackClick,
                                modifier = Modifier.padding(bottom = 16.dp),
                            ) {
                                Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                            }
                        }

                        if (header != null) {
                            header()
                        }

                        AlbumHeader(
                            album = album,
                            songs = songs,
                            isWide = true,
                            onArtistClick = onArtistClick,
                            onPlayAll = onPlayAll,
                            onShuffle = onShuffle,
                            onFavorite = onFavorite,
                            isFavorite = isFavorite,
                            playLabel = text.play,
                            shuffleLabel = text.shuffle,
                        )

                        if (!description.isNullOrBlank()) {
                            Spacer(Modifier.height(16.dp))
                            ExpandableText(
                                text = description,
                                showMoreText = text.showMore,
                                showLessText = text.showLess,
                            )
                        }
                    }

                    // Right Panel: List
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 32.dp),
                    ) {
                        itemsIndexed(songs, key = { index, song -> "${song.id}_$index" }) { index, song ->
                            trackContainer(song) {
                                SongListItem(
                                    song = song,
                                    index = index,
                                    isCurrent = song.id == currentSongId,
                                    isPlaying = isPlaying,
                                    onClick = { onTrackClick(song, index) },
                                    onShowMenu = { onTrackMenuClick(song) },
                                    onArtistClick = onArtistClick,
                                )
                            }
                        }

                        if (otherVersions.isNotEmpty()) {
                            item(key = "other_versions_title") {
                                Text(
                                    text = text.otherVersions,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }

                            item(key = "other_versions_list") {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    items(otherVersions, key = { it.id }) { other ->
                                        OtherVersionItem(
                                            album = other,
                                            onClick = { onAlbumClick(other.id) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Mobile Layout: Single Column
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val itemModifier =
                    Modifier
                        .widthIn(max = 1400.dp)
                        .fillMaxWidth()
                        .padding(
                            horizontal =
                                when {
                                    isMedium -> 16.dp
                                    else -> 0.dp
                                },
                        )

                if (onBackClick != null) {
                    item(key = "back_button") {
                        Box(itemModifier.padding(16.dp), contentAlignment = Alignment.CenterStart) {
                            FilledTonalIconButton(onClick = onBackClick) {
                                Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                            }
                        }
                    }
                }

                if (header != null) {
                    item(key = "custom_header") {
                        Box(itemModifier) {
                            header()
                        }
                    }
                }

                item(key = "header") {
                    Box(itemModifier) {
                        AlbumHeader(
                            album = album,
                            songs = songs,
                            isWide = false,
                            onArtistClick = onArtistClick,
                            onPlayAll = onPlayAll,
                            onShuffle = onShuffle,
                            onFavorite = onFavorite,
                            isFavorite = isFavorite,
                            playLabel = text.play,
                            shuffleLabel = text.shuffle,
                            isMedium = isMedium,
                        )
                    }
                }

                if (!description.isNullOrBlank()) {
                    item(key = "description") {
                        Box(itemModifier) {
                            ExpandableText(
                                text = description,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                showMoreText = text.showMore,
                                showLessText = text.showLess,
                            )
                        }
                    }
                }

                itemsIndexed(songs, key = { index, song -> "${song.id}_$index" }) { index, song ->
                    Box(itemModifier) {
                        trackContainer(song) {
                            SongListItem(
                                song = song,
                                index = index,
                                isCurrent = song.id == currentSongId,
                                isPlaying = isPlaying,
                                onClick = { onTrackClick(song, index) },
                                onShowMenu = { onTrackMenuClick(song) },
                                onArtistClick = onArtistClick,
                            )
                        }
                    }
                }

                if (otherVersions.isNotEmpty()) {
                    item(key = "other_versions_title") {
                        Box(itemModifier) {
                            Text(
                                text = text.otherVersions,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }

                    item(key = "other_versions_list") {
                        Box(itemModifier) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                items(otherVersions, key = { it.id }) { other ->
                                    OtherVersionItem(
                                        album = other,
                                        onClick = { onAlbumClick(other.id) },
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(32.dp))
                }
            }
        }
    }
}
