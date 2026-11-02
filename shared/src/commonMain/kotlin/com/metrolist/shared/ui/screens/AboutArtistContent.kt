@file:OptIn(ExperimentalMaterial3Api::class)

package com.metrolist.shared.ui.screens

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
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.about
import com.metrolist.shared.generated.resources.artist_monthly_audience
import com.metrolist.shared.generated.resources.artist_photo_content_description
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.could_not_load_info
import com.metrolist.shared.generated.resources.genres
import com.metrolist.shared.generated.resources.lastfm_link_text
import com.metrolist.shared.generated.resources.lastfm_profile_hint
import com.metrolist.shared.generated.resources.no_bio_hint
import com.metrolist.shared.generated.resources.no_bio_title
import com.metrolist.shared.generated.resources.show_less
import com.metrolist.shared.generated.resources.show_more
import com.metrolist.shared.generated.resources.subscribers
import com.metrolist.shared.generated.resources.total_views
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.ExpandableText
import com.metrolist.shared.ui.components.images.AsyncImage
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
    val galleryPhotos = uiState.lastFmData?.photos.orEmpty()
    val galleryState = rememberCarouselState { galleryPhotos.size }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = artistName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(Res.string.back),
                        )
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
            )
        },
    ) { padding ->
        when {
            uiState.isLoading && uiState.lastFmData == null -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    ContainedLoadingIndicator()
                }
            }

            uiState.hasError && uiState.lastFmData == null -> {
                LazyColumn(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(padding),
                    contentPadding = PaddingValues(bottom = 32.dp),
                ) {
                    val heroImage = info?.thumbnail
                    if (!heroImage.isNullOrBlank()) {
                        item(key = "hero") {
                            AsyncImage(
                                url = heroImage,
                                contentDescription = null,
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .height(300.dp)
                                        .padding(horizontal = 16.dp)
                                        .clip(RoundedCornerShape(16.dp)),
                                contentScale = ContentScale.Crop,
                            )
                        }
                    }

                    item(key = "error") {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .padding(top = 24.dp),
                        ) {
                            Text(
                                text = artistName,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(16.dp))
                            LastfmHintCard(
                                title = stringResource(Res.string.could_not_load_info),
                                bodyText = stringResource(Res.string.lastfm_profile_hint),
                                artistName = artistName,
                            )
                        }
                    }
                }
            }

            else -> {
                val tags = uiState.lastFmData?.tags.orEmpty()

                val lastFmSummary = uiState.lastFmData?.summary
                val description = info?.description?.takeIf { it.isNotBlank() } ?: lastFmSummary
                val listenerCount = monthlyListenersCount(info?.monthlyListeners)

                @Composable
                fun Gallery() {
                    HorizontalMultiBrowseCarousel(
                        state = galleryState,
                        preferredItemWidth = 280.dp,
                        itemSpacing = 12.dp,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        modifier = Modifier.fillMaxWidth().height(300.dp).carouselScroll(galleryState),
                    ) { index ->
                        AsyncImage(
                            url = galleryPhotos[index].url,
                            contentDescription = stringResource(Res.string.artist_photo_content_description, artistName),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().maskClip(MaterialTheme.shapes.large),
                        )
                    }
                }

                fun LazyListScope.details() {
                    val stats =
                        listOf(
                            Res.string.artist_monthly_audience to listenerCount,
                            Res.string.subscribers to info?.subscribers,
                        ).filter { !it.second.isNullOrBlank() }
                    if (stats.isNotEmpty()) {
                        item(key = "stats") {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 24.dp),
                                horizontalArrangement = Arrangement.spacedBy(32.dp),
                            ) {
                                stats.forEach { (label, count) ->
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            count.orEmpty(),
                                            style = MaterialTheme.typography.headlineMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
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

                    if (!description.isNullOrBlank()) {
                        item(key = "description") {
                            ArtistDetailSection(stringResource(Res.string.about)) {
                                ExpandableText(
                                    text = description,
                                    collapsedMaxLines = 6,
                                    showMoreText = stringResource(Res.string.show_more),
                                    showLessText = stringResource(Res.string.show_less),
                                )
                            }
                        }
                    }

                    if (tags.isNotEmpty()) {
                        item(key = "tags") {
                            ArtistDetailSection(stringResource(Res.string.genres)) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    items(tags) { tag ->
                                        Surface(
                                            shape = RoundedCornerShape(100.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                        ) {
                                            Text(
                                                text = tag,
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val viewCount = info?.viewCount
                    if (!viewCount.isNullOrBlank()) {
                        item(key = "views") {
                            ArtistDetailSection(stringResource(Res.string.total_views)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = MetrolistIcons.Outlined.Info,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = viewCount,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    if (description.isNullOrBlank() && !uiState.isLoading) {
                        item(key = "no_bio_hint") {
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .padding(top = 16.dp),
                            ) {
                                LastfmHintCard(
                                    title = stringResource(Res.string.no_bio_title),
                                    bodyText = stringResource(Res.string.no_bio_hint),
                                    artistName = artistName,
                                )
                            }
                        }
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    if (maxWidth >= WIDE_LAYOUT_WIDTH && galleryPhotos.isNotEmpty()) {
                        // The gallery stays put beside the details, which scroll on their own.
                        Row(Modifier.widthIn(max = 1400.dp).fillMaxSize()) {
                            Column(Modifier.width(GALLERY_MAX_WIDTH).padding(vertical = 16.dp)) {
                                Gallery()
                            }
                            LazyColumn(
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                contentPadding = PaddingValues(bottom = 32.dp),
                            ) { details() }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 32.dp),
                        ) {
                            if (galleryPhotos.isNotEmpty()) item(key = "gallery") { Gallery() }
                            details()
                        }
                    }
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
