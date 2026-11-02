@file:OptIn(ExperimentalMaterial3Api::class)

package com.metrolist.shared.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.about
import com.metrolist.shared.generated.resources.artist_lastfm_biography
import com.metrolist.shared.generated.resources.artist_lastfm_listeners
import com.metrolist.shared.generated.resources.artist_lastfm_read_more
import com.metrolist.shared.generated.resources.artist_lastfm_scrobbles
import com.metrolist.shared.generated.resources.artist_monthly_audience
import com.metrolist.shared.generated.resources.artist_photo_content_description
import com.metrolist.shared.generated.resources.artist_similar_artists
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.could_not_load_info
import com.metrolist.shared.generated.resources.genres
import com.metrolist.shared.generated.resources.lastfm_link_text
import com.metrolist.shared.generated.resources.lastfm_profile_hint
import com.metrolist.shared.generated.resources.loading
import com.metrolist.shared.generated.resources.no_bio_hint
import com.metrolist.shared.generated.resources.no_bio_title
import com.metrolist.shared.generated.resources.show_less
import com.metrolist.shared.generated.resources.show_more
import com.metrolist.shared.generated.resources.subscribers
import com.metrolist.shared.generated.resources.total_views
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.ui.components.ExpandableText
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.loadingShimmer
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.utils.carouselScroll
import com.metrolist.shared.utils.Logger
import com.metrolist.shared.utils.monthlyListenersCount
import com.metrolist.shared.viewmodels.AboutArtistViewModel
import org.jetbrains.compose.resources.stringResource

@Composable
fun AboutArtistContent(
    artistName: String,
    info: ArtistItem?,
    uiState: AboutArtistViewModel.AboutArtistUiState,
    onBackClick: () -> Unit,
) {
    val data = uiState.lastFmData
    val loading = uiState.isLoading && data == null
    val galleryPhotos = (listOfNotNull(info?.thumbnail?.takeIf(String::isNotBlank)) + data?.photos.orEmpty().map { it.url }).distinct()
    val galleryState = rememberCarouselState { galleryPhotos.size }
    val uriHandler = LocalUriHandler.current
    val loadingText = stringResource(Res.string.loading)

    fun openLastFm(name: String) {
        runCatching { uriHandler.openUri(LastFM.artistPageUrl(name)) }
            .onFailure { Logger.w(TAG, "unable to open Last.fm profile", it) }
    }

    @Composable
    fun Gallery() {
        if (galleryPhotos.isEmpty()) {
            Spacer(
                Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .height(300.dp)
                    .loadingShimmer()
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            )
        } else {
            HorizontalMultiBrowseCarousel(
                state = galleryState,
                preferredItemWidth = 280.dp,
                itemSpacing = 12.dp,
                contentPadding = PaddingValues(0.dp),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(300.dp)
                        .carouselScroll(galleryState),
            ) { index ->
                Box(Modifier.fillMaxSize().maskClip(MaterialTheme.shapes.large)) {
                    if (loading) {
                        Spacer(Modifier.fillMaxSize().loadingShimmer().background(MaterialTheme.colorScheme.surfaceContainerHigh))
                    }
                    AsyncImage(
                        url = galleryPhotos[index],
                        contentDescription = stringResource(Res.string.artist_photo_content_description, artistName),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }

    fun LazyListScope.details() {
        if (loading) {
            item(key = "loading") {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 24.dp)
                        .clearAndSetSemantics {
                            contentDescription = loadingText
                            liveRegion = LiveRegionMode.Polite
                        }.loadingShimmer(),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    val color = MaterialTheme.colorScheme.surfaceContainerHigh
                    Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                        repeat(2) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Spacer(Modifier.fillMaxWidth(0.8f).height(32.dp).background(color, MaterialTheme.shapes.small))
                                Spacer(Modifier.fillMaxWidth(0.6f).height(20.dp).background(color, MaterialTheme.shapes.small))
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Spacer(Modifier.width(100.dp).height(28.dp).background(color, MaterialTheme.shapes.small))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            repeat(3) { Spacer(Modifier.weight(1f).height(36.dp).background(color, RoundedCornerShape(100.dp))) }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Spacer(Modifier.fillMaxWidth(0.5f).height(28.dp).background(color, MaterialTheme.shapes.small))
                        repeat(6) { index ->
                            val lineWidth = if (index == 5) 0.6f else 1f
                            Spacer(Modifier.fillMaxWidth(lineWidth).height(18.dp).background(color, MaterialTheme.shapes.small))
                        }
                    }
                }
            }
            return
        }
        val stats =
            listOf(
                Res.string.artist_lastfm_listeners to data?.listeners,
                Res.string.artist_lastfm_scrobbles to data?.scrobbles,
                Res.string.artist_monthly_audience to monthlyListenersCount(info?.monthlyListeners),
                Res.string.subscribers to info?.subscribers,
            ).filter { !it.second.isNullOrBlank() }
        if (stats.isNotEmpty()) {
            item(key = "stats") {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    stats.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                            row.forEach { (label, count) ->
                                Column(Modifier.weight(1f)) {
                                    Text(count.orEmpty(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        stringResource(label),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if (!data?.tags.isNullOrEmpty()) {
            item(key = "tags") {
                ArtistDetailSection(stringResource(Res.string.genres)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(data.tags) { tag ->
                            Surface(shape = RoundedCornerShape(100.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                                Text(
                                    tag,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }
            }
        }
        if (!data?.summary.isNullOrBlank()) {
            item(key = "lastfm_bio") {
                ArtistDetailSection(stringResource(Res.string.artist_lastfm_biography)) {
                    ExpandableText(
                        text = data.summary,
                        collapsedMaxLines = 6,
                        showMoreText = stringResource(Res.string.show_more),
                        showLessText = stringResource(Res.string.show_less),
                    )
                    TextButton(onClick = { openLastFm(artistName) }) { Text(stringResource(Res.string.artist_lastfm_read_more)) }
                }
            }
        }
        if (!info?.description.isNullOrBlank()) {
            item(key = "description") {
                ArtistDetailSection(stringResource(Res.string.about)) {
                    ExpandableText(
                        text = info.description,
                        collapsedMaxLines = 6,
                        showMoreText = stringResource(Res.string.show_more),
                        showLessText = stringResource(Res.string.show_less),
                    )
                }
            }
        }
        if (!data?.similarArtists.isNullOrEmpty()) {
            item(key = "similar") {
                ArtistDetailSection(stringResource(Res.string.artist_similar_artists)) {
                    data.similarArtists.forEach { name ->
                        TextButton(onClick = { openLastFm(name) }) { Text(name) }
                    }
                }
            }
        }
        if (!info?.viewCount.isNullOrBlank()) {
            item(key = "views") {
                ArtistDetailSection(stringResource(Res.string.total_views)) {
                    Text(info.viewCount, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (info?.description.isNullOrBlank() && data?.summary.isNullOrBlank()) {
            item(key = "no_bio_hint") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 24.dp)) {
                    LastfmHintCard(
                        title = stringResource(if (uiState.hasError) Res.string.could_not_load_info else Res.string.no_bio_title),
                        bodyText = stringResource(if (uiState.hasError) Res.string.lastfm_profile_hint else Res.string.no_bio_hint),
                        artistName = artistName,
                    )
                }
            }
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(artistName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            val showGallery = loading || galleryPhotos.isNotEmpty()
            if (maxWidth >= WIDE_LAYOUT_WIDTH && showGallery) {
                Row(Modifier.widthIn(max = 1400.dp).fillMaxSize()) {
                    Column(Modifier.width(GALLERY_MAX_WIDTH).padding(vertical = 16.dp)) { Gallery() }
                    LazyColumn(Modifier.weight(1f).fillMaxHeight(), contentPadding = PaddingValues(bottom = 32.dp)) { details() }
                }
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
                    if (showGallery) item(key = "gallery") { Gallery() }
                    details()
                }
            }
        }
    }
}

private const val TAG = "AboutArtist"
private val GALLERY_MAX_WIDTH = 520.dp
private val WIDE_LAYOUT_WIDTH = 960.dp

@Composable
private fun LastfmHintCard(
    title: String,
    bodyText: String,
    artistName: String,
) {
    val uriHandler = LocalUriHandler.current
    val lastfmUrl = LastFM.artistPageUrl(artistName)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = bodyText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(
                onClick = {
                    runCatching { uriHandler.openUri(lastfmUrl) }
                        .onFailure { Logger.w(TAG, "unable to open Last.fm profile", it) }
                },
                modifier = Modifier.align(Alignment.End),
            ) {
                Text(stringResource(Res.string.lastfm_link_text))
            }
        }
    }
}

@Composable
private fun ArtistDetailSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 24.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        content()
    }
}
