package com.metrolist.shared.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.components.AlbumHeader
import com.metrolist.shared.ui.components.OtherVersionItem
import com.metrolist.shared.ui.components.SongListItem

data class AlbumContentText(
    val play: String,
    val shuffle: String,
    val addToFavorites: String,
    val removeFromFavorites: String,
    val songs: String,
    val otherVersions: String,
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
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    currentSongId: String? = null,
    isPlaying: Boolean = false,
    description: String? = null,
    otherVersions: List<AlbumItem> = emptyList(),
    onAlbumClick: (String) -> Unit = {},
    header: @Composable (() -> Unit)? = null
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth > 600.dp
        
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding
        ) {
            if (header != null) {
                item(key = "custom_header") {
                    header()
                }
            }
            
            item(key = "header") {
                AlbumHeader(
                    album = album,
                    songs = songs,
                    isWide = isWide,
                    onArtistClick = onArtistClick,
                    onPlayAll = onPlayAll,
                    onShuffle = onShuffle,
                    onFavorite = onFavorite,
                    isFavorite = isFavorite,
                    playLabel = text.play,
                    shuffleLabel = text.shuffle
                )
            }
            
            if (!description.isNullOrBlank()) {
                item(key = "description") {
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            
            itemsIndexed(songs, key = { index, song -> "${song.id}_$index" }) { index, song ->
                SongListItem(
                    song = song,
                    index = index,
                    isCurrent = song.id == currentSongId,
                    isPlaying = isPlaying,
                    onClick = { onTrackClick(song, index) },
                    onShowMenu = { onTrackMenuClick(song) }
                )
            }
            
            if (otherVersions.isNotEmpty()) {
                item(key = "other_versions_title") {
                    Text(
                        text = text.otherVersions,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(16.dp)
                    )
                }
                
                item(key = "other_versions_list") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(otherVersions, key = { it.id }) { other ->
                            OtherVersionItem(
                                album = other,
                                onClick = { onAlbumClick(other.id) }
                            )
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
