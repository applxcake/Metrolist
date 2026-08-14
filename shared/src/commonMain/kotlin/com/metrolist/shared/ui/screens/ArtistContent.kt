package com.metrolist.shared.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.ui.components.SectionTitle
import com.metrolist.shared.ui.components.YTGridItem
import com.metrolist.shared.ui.components.YTListItem
import com.metrolist.shared.ui.components.images.AsyncImage

data class ArtistContentText(
    val subscribers: String,
    val monthlyListeners: String,
    val latestRelease: String,
    val topTracks: String,
    val albums: String,
    val singles: String,
    val playlists: String,
    val similarArtists: String,
    val about: String,
    val shuffle: String,
    val playAll: String,
    val fansAlsoLike: String,
    val viewAll: String = "View all",
)

@Composable
fun ArtistContent(
    artist: ArtistItem,
    sections: Map<String, List<YTItem>>,
    text: ArtistContentText,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: (YTItem) -> Unit,
    onViewAllClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    header: @Composable (() -> Unit)? = null,
    showArtistHeader: Boolean = true,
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
            
            if (showArtistHeader) {
                item(key = "artist_header") {
                    ArtistHeader(
                        artist = artist,
                        isWide = isWide,
                        text = text
                    )
                }
            }
            
            renderArtistSections(
                sections = sections,
                text = text,
                onItemClick = onItemClick,
                onItemLongClick = onItemLongClick,
                onViewAllClick = onViewAllClick
            )
        }
    }
}

fun LazyListScope.renderArtistSections(
    sections: Map<String, List<YTItem>>,
    text: ArtistContentText,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: (YTItem) -> Unit,
    onViewAllClick: (String) -> Unit,
) {
    sections.forEach { (title, items) ->
        if (items.isNotEmpty() && title != "header") {
            item(key = "section_$title") {
                SectionTitle(
                    title = title,
                    modifier = Modifier.padding(horizontal = 16.dp),
                    onClick = { onViewAllClick(title) },
                    seeAllLabel = text.viewAll
                )
            }
            
            item(key = "section_content_$title") {
                ArtistSectionContent(
                    title = title,
                    items = items,
                    onItemClick = onItemClick,
                    onItemLongClick = onItemLongClick
                )
            }
            
            item(key = "section_gap_$title") {
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun ArtistHeader(
    artist: ArtistItem,
    isWide: Boolean,
    text: ArtistContentText
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        horizontalAlignment = if (isWide) Alignment.Start else Alignment.CenterHorizontally
    ) {
        AsyncImage(
            url = artist.thumbnail ?: "",
            modifier = Modifier.size(if (isWide) 200.dp else 160.dp).clip(CircleShape),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop
        )
        
        Spacer(Modifier.height(16.dp))
        
        Text(
            text = artist.title,
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            textAlign = if (isWide) androidx.compose.ui.text.style.TextAlign.Start else androidx.compose.ui.text.style.TextAlign.Center
        )
        
        artist.subscribers?.let {
            Text(
                text = "$it ${text.subscribers}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ArtistSectionContent(
    title: String,
    items: List<YTItem>,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: (YTItem) -> Unit
) {
    if (title.lowercase().contains("track") || title.lowercase().contains("song")) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            items.take(5).forEach { item ->
                YTListItem(
                    item = item,
                    onClick = { onItemClick(item) },
                    onShowMenu = { onItemLongClick(item) }
                )
            }
        }
    } else {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(items, key = { it.id }) { item ->
                Box(Modifier.width(150.dp)) {
                    YTGridItem(
                        item = item,
                        onClick = { onItemClick(item) },
                        onLongClick = { onItemLongClick(item) }
                    )
                }
            }
        }
    }
}
