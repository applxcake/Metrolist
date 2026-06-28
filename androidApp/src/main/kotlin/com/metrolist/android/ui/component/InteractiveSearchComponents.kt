/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Interactive Search Components - Complete stuff/app implementation
 */

package com.metrolist.android.ui.component

import com.metrolist.shared.ui.icons.MetrolistIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import com.metrolist.shared.utils.formatDuration
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings

/**
 * Interactive search result item for songs with play/pause functionality
 */
@Composable
fun InteractiveSongItem(
    song: SongItem,
    isPlaying: Boolean,
    isCurrentSong: Boolean,
    onPlayClick: (SongItem) -> Unit,
    onMenuClick: (SongItem) -> Unit,
    onSwipeAddToQueue: ((SongItem) -> Unit)? = null,
    onSwipePlayNext: ((SongItem) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    SwipeGestureHandler(
        onSwipeLeft = { onSwipeAddToQueue?.invoke(song) },
        onSwipeRight = { onSwipePlayNext?.invoke(song) },
        enabled = Settings.shared.swipeToSong && onSwipeAddToQueue != null && onSwipePlayNext != null,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable { onPlayClick(song) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
         // Thumbnail
         Box(
             modifier =
                 Modifier
                     .size(48.dp)
                     .clip(RoundedCornerShape(4.dp)),
         ) {
             song.thumbnail?.let {
                 AsyncImage(
                     url = it,
                     contentDescription = song.title,
                     contentScale = ContentScale.Crop,
                     modifier = Modifier.fillMaxSize(),
                 )
             }

            // Play/pause overlay indicator
            if (isCurrentSong) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.4f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isPlaying) MetrolistIcons.Default.Pause else MetrolistIcons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Song info
        Column(
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (isCurrentSong) FontWeight.Bold else FontWeight.Normal,
                color =
                    if (isCurrentSong) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = song.artists.joinToString(", ") { it.name },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                song.duration?.let { duration ->
                    Text(
                        text = " • ${formatDuration(duration * 1000)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (song.isExplicit) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier.size(14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "E",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                            fontSize = MaterialTheme.typography.labelSmall.fontSize,
                        )
                    }
                }
            }
        }

        // Menu button
        IconButton(
            onClick = { onMenuClick(song) },
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                imageVector = MetrolistIcons.Default.MoreVert,
                contentDescription = "More options",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        }
    }
}

/**
 * Interactive search result item for albums with navigation
 */
@Composable
fun InteractiveAlbumItem(
    album: AlbumItem,
    onAlbumClick: (AlbumItem) -> Unit,
    onMenuClick: (AlbumItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clickable { onAlbumClick(album) }
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
         // Album thumbnail
         Box(
             modifier =
                 Modifier
                     .size(48.dp)
                     .clip(RoundedCornerShape(4.dp)),
         ) {
             album.thumbnail?.let {
                 AsyncImage(
                     url = it,
                     contentDescription = album.title,
                     contentScale = ContentScale.Crop,
                     modifier = Modifier.fillMaxSize(),
                 )
             }
         }

        Spacer(modifier = Modifier.width(12.dp))

        // Album info
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = album.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Text(
                text = album.artists.joinToString(", ") { it.name },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            album.year?.let { year ->
                Text(
                    text = year,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Menu button
        IconButton(
            onClick = { onMenuClick(album) },
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                imageVector = MetrolistIcons.Default.MoreVert,
                contentDescription = "More options",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * Interactive search result item for artists with navigation
 */
@Composable
fun InteractiveArtistItem(
    artist: ArtistItem,
    onArtistClick: (ArtistItem) -> Unit,
    onMenuClick: (ArtistItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clickable { onArtistClick(artist) }
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
         // Artist thumbnail (circular)
         Box(
             modifier =
                 Modifier
                     .size(48.dp)
                     .clip(RoundedCornerShape(24.dp)),
         ) {
             artist.thumbnail?.let {
                 AsyncImage(
                     url = it,
                     contentDescription = artist.title,
                     contentScale = ContentScale.Crop,
                     modifier = Modifier.fillMaxSize(),
                 )
             }
         }

        Spacer(modifier = Modifier.width(12.dp))

        // Artist info
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = artist.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            artist.subscribers?.let { subscribers ->
                Text(
                    text = subscribers,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Menu button
        IconButton(
            onClick = { onMenuClick(artist) },
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                imageVector = MetrolistIcons.Default.MoreVert,
                contentDescription = "More options",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * Interactive search result item for playlists with navigation
 */
@Composable
fun InteractivePlaylistItem(
    playlist: PlaylistItem,
    onPlaylistClick: (PlaylistItem) -> Unit,
    onMenuClick: (PlaylistItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clickable { onPlaylistClick(playlist) }
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Playlist thumbnail
        Box(
            modifier =
                Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(4.dp)),
        ) {
            AsyncImage(
                url = playlist.thumbnail,
                contentDescription = playlist.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Playlist info
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            playlist.author?.let { author ->
                Text(
                    text = author,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            playlist.songCount?.let { songCount ->
                Text(
                    text = songCount,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Menu button
        IconButton(
            onClick = { onMenuClick(playlist) },
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                imageVector = MetrolistIcons.Default.MoreVert,
                contentDescription = "More options",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * Search filter chips row with Material 3 design
 */
@Composable
fun SearchFilterChips(
    selectedFilter: String,
    onFilterSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        items(searchFilterOptions) { filter ->
            FilterChip(
                onClick = { onFilterSelected(filter.id) },
                label = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            filter.iconRes,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(filter.displayName)
                    }
                },
                selected = selectedFilter == filter.id,
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
            )
        }
    }
}

data class SearchFilterOption(
    val id: String,
    val displayName: String,
    val iconRes: ImageVector,
)

val searchFilterOptions =
    listOf(
        SearchFilterOption("ALL", "All", MetrolistIcons.Outlined.GridView),
        SearchFilterOption("SONGS", "Songs", MetrolistIcons.Outlined.MusicNote),
        SearchFilterOption("ALBUMS", "Albums", MetrolistIcons.Outlined.Album),
        SearchFilterOption("ARTISTS", "Artists", MetrolistIcons.Outlined.Person),
        SearchFilterOption("PLAYLISTS", "Playlists", MetrolistIcons.Outlined.LibraryMusic),
    )
