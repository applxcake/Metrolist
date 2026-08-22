package com.metrolist.shared.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.ui.components.SectionTitle
import com.metrolist.shared.ui.components.YTGridItem
import com.metrolist.shared.ui.components.YTListItem
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons

data class ArtistContentText(
    val subscribers: String,
    val monthlyListeners: String,
    val monthlyAudience: String = "monthly audience",
    val latestRelease: String,
    val topTracks: String,
    val albums: String,
    val singles: String,
    val playlists: String,
    val similarArtists: String,
    val about: String,
    val shuffle: String,
    val playAll: String,
    val radio: String = "Radio",
    val fansAlsoLike: String,
    val viewAll: String = "View all",
    val more: String = "MORE",
    val showLess: String = "SHOW LESS",
)

@Composable
fun ArtistContent(
    artist: ArtistItem,
    sections: Map<String, List<YTItem>>,
    text: ArtistContentText,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: (YTItem) -> Unit,
    onViewAllClick: (String) -> Unit,
    onShuffleClick: () -> Unit = {},
    onMixClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    header: @Composable (() -> Unit)? = null,
    footer: @Composable (() -> Unit)? = null,
    showArtistHeader: Boolean = true,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val isWide = maxWidth > 840.dp

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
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
                        text = text,
                        onShuffleClick = onShuffleClick,
                        onMixClick = onMixClick,
                    )
                }
            }

            renderArtistSections(
                sections = sections,
                text = text,
                onItemClick = onItemClick,
                onItemLongClick = onItemLongClick,
                onViewAllClick = onViewAllClick,
                isWide = isWide,
            )

            if (footer != null) {
                item(key = "custom_footer") {
                    footer()
                }
            }
        }
    }
}

fun LazyListScope.renderArtistSections(
    sections: Map<String, List<YTItem>>,
    text: ArtistContentText,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: (YTItem) -> Unit,
    onViewAllClick: (String) -> Unit,
    isWide: Boolean = false,
) {
    sections.forEach { (title, items) ->
        if (items.isNotEmpty() && title != "header") {
            item(key = "section_$title") {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(modifier = Modifier.widthIn(max = 1400.dp)) {
                        SectionTitle(
                            title = title,
                            modifier = Modifier.padding(horizontal = 16.dp),
                            onClick = { onViewAllClick(title) },
                            seeAllLabel = text.viewAll,
                            isWide = isWide,
                        )

                        ArtistSectionContent(
                            title = title,
                            items = items,
                            onItemClick = onItemClick,
                            onItemLongClick = onItemLongClick,
                            isWide = isWide,
                        )

                        Spacer(Modifier.height(if (isWide) 32.dp else 24.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistHeader(
    artist: ArtistItem,
    isWide: Boolean,
    text: ArtistContentText,
    onShuffleClick: () -> Unit = {},
    onMixClick: () -> Unit = {},
) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = if (isWide) 400.dp else 320.dp),
    ) {
        // Banner background
        if (artist.banner != null) {
            AsyncImage(
                url = artist.banner,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            // Expressive Scrim
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors =
                                    listOf(
                                        Color.Transparent,
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.4f),
                                        MaterialTheme.colorScheme.surface,
                                    ),
                            ),
                        ),
            )
        }

        // Content
        Box(modifier = Modifier.fillMaxSize().padding(bottom = 32.dp), contentAlignment = Alignment.BottomCenter) {
            Column(
                modifier =
                    Modifier
                        .widthIn(max = 1400.dp)
                        .fillMaxWidth()
                        .padding(horizontal = if (isWide) 48.dp else 16.dp),
                horizontalAlignment = if (isWide) Alignment.Start else Alignment.CenterHorizontally,
            ) {
                if (!isWide || artist.banner == null) {
                    AsyncImage(
                        url = artist.thumbnail ?: "",
                        modifier =
                            Modifier
                                .size(if (isWide) 200.dp else 160.dp)
                                .clip(CircleShape),
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(Modifier.height(16.dp))
                }

                Text(
                    text = artist.title,
                    style = if (isWide) MaterialTheme.typography.displayMedium else MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = if (isWide) TextAlign.Start else TextAlign.Center,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (isWide) Arrangement.Start else Arrangement.Center,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    artist.monthlyListeners?.let {
                        Text(
                            text = "$it ${text.monthlyListeners}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } ?: artist.subscribers?.let {
                        Text(
                            text = "$it ${text.subscribers}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(Modifier.height(24.dp))

                // M3E Buttons
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Shuffle Button
                    Surface(
                        onClick = onShuffleClick,
                        modifier = Modifier.height(44.dp),
                        shape = RoundedCornerShape(100.dp),
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(MetrolistIcons.Default.Shuffle, null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(text.shuffle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Mix/Radio Button
                    Surface(
                        onClick = onMixClick,
                        modifier = Modifier.height(44.dp),
                        shape = RoundedCornerShape(100.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        border =
                            androidx.compose.foundation.BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(MetrolistIcons.Outlined.Sensors, null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(text.radio, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistSectionContent(
    title: String,
    items: List<YTItem>,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: (YTItem) -> Unit,
    isWide: Boolean = false,
) {
    if (title.lowercase().contains("track") || title.lowercase().contains("song")) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            items.take(5).forEach { item ->
                YTListItem(
                    item = item,
                    onClick = { onItemClick(item) },
                    onShowMenu = { onItemLongClick(item) },
                    clickableMetadata = isWide,
                )
            }
        }
    } else {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(if (isWide) 16.dp else 12.dp),
        ) {
            items(items, key = { it.id }) { item ->
                Box(Modifier.width(if (isWide) 230.dp else 150.dp)) {
                    YTGridItem(
                        item = item,
                        onClick = { onItemClick(item) },
                        onLongClick = { onItemLongClick(item) },
                        imageSize = if (isWide) 220.dp else 140.dp,
                        clickableMetadata = isWide,
                    )
                }
            }
        }
    }
}
