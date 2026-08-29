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
        val isWide = maxWidth >= 960.dp
        val isMedium = maxWidth >= 600.dp && !isWide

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
                        isMedium = isMedium,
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
                isMedium = isMedium,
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
    isMedium: Boolean = false,
) {
    sections.forEach { (title, items) ->
        if (items.isNotEmpty() && title != "header") {
            item(key = "section_$title") {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(modifier = Modifier.widthIn(max = 1400.dp)) {
                        SectionTitle(
                            title = title,
                            modifier = Modifier.padding(horizontal = if (isWide) 24.dp else 16.dp),
                            onClick = { onViewAllClick(title) },
                            seeAllLabel = text.viewAll,
                            isWide = isWide || isMedium,
                        )

                        ArtistSectionContent(
                            title = title,
                            items = items,
                            onItemClick = onItemClick,
                            onItemLongClick = onItemLongClick,
                            isWide = isWide,
                            isMedium = isMedium,
                        )

                        Spacer(Modifier.height(if (isWide) 32.dp else 20.dp))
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
    isMedium: Boolean = false,
    text: ArtistContentText,
    onShuffleClick: () -> Unit = {},
    onMixClick: () -> Unit = {},
) {
    val isSpacious = isWide || isMedium
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(
                    min =
                        when {
                            isWide -> 380.dp
                            isMedium -> 280.dp
                            else -> 220.dp
                        },
                ),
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
        val bottomPadding =
            when {
                isWide -> 32.dp
                else -> 20.dp
            }
        Box(modifier = Modifier.fillMaxSize().padding(bottom = bottomPadding), contentAlignment = Alignment.BottomCenter) {
            Column(
                modifier =
                    Modifier
                        .widthIn(max = 1400.dp)
                        .fillMaxWidth()
                        .padding(
                            horizontal =
                                when {
                                    isWide -> 48.dp
                                    isMedium -> 28.dp
                                    else -> 16.dp
                                },
                        ),
                horizontalAlignment = if (isSpacious) Alignment.Start else Alignment.CenterHorizontally,
            ) {
                if (!isWide || artist.banner == null) {
                    AsyncImage(
                        url = artist.thumbnail ?: "",
                        modifier =
                            Modifier
                                .size(
                                    when {
                                        isWide -> 180.dp
                                        isMedium -> 120.dp
                                        else -> 96.dp
                                    },
                                ).clip(CircleShape),
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(Modifier.height(12.dp))
                }

                Text(
                    text = artist.title,
                    style =
                        when {
                            isWide -> MaterialTheme.typography.displayMedium
                            isMedium -> MaterialTheme.typography.headlineLarge
                            else -> MaterialTheme.typography.headlineMedium
                        },
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = if (isSpacious) TextAlign.Start else TextAlign.Center,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (isSpacious) Arrangement.Start else Arrangement.Center,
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
    isMedium: Boolean = false,
) {
    val isSpacious = isWide || isMedium
    val sectionHorizontalPadding =
        when {
            isWide -> 24.dp
            else -> 16.dp
        }
    if (title.lowercase().contains("track") || title.lowercase().contains("song")) {
        Column(modifier = Modifier.padding(horizontal = sectionHorizontalPadding)) {
            items.take(5).forEach { item ->
                YTListItem(
                    item = item,
                    onClick = { onItemClick(item) },
                    onShowMenu = { onItemLongClick(item) },
                    clickableMetadata = isSpacious,
                )
            }
        }
    } else {
        val itemWidth =
            when {
                isWide -> 210.dp
                isMedium -> 160.dp
                else -> 140.dp
            }
        val imageSize =
            when {
                isWide -> 200.dp
                isMedium -> 150.dp
                else -> 130.dp
            }
        val rowSpacing =
            when {
                isWide -> 16.dp
                else -> 12.dp
            }
        LazyRow(
            contentPadding = PaddingValues(horizontal = sectionHorizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(rowSpacing),
        ) {
            items(items, key = { it.id }) { item ->
                Box(Modifier.width(itemWidth)) {
                    YTGridItem(
                        item = item,
                        onClick = { onItemClick(item) },
                        onLongClick = { onItemLongClick(item) },
                        imageSize = imageSize,
                        clickableMetadata = isSpacious,
                    )
                }
            }
        }
    }
}
