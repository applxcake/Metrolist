@file:OptIn(ExperimentalMaterial3Api::class)

package com.metrolist.android.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.carousel.HorizontalCenteredHeroCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import coil3.ImageLoader
import coil3.request.ImageRequest
import com.metrolist.android.R
import com.metrolist.android.utils.startActivitySafely
import com.metrolist.android.viewmodels.AboutArtistViewModel
import com.metrolist.android.viewmodels.ArtistViewModel
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.ExpandableText
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf
import timber.log.Timber

@Composable
fun AboutArtistScreen(
    artistId: String,
    artistName: String,
    onBackClick: () -> Unit,
    artistViewModel: ArtistViewModel =
        koinViewModel(
            key = "about_artist_yt_$artistId",
            parameters = { parametersOf(artistId) },
        ),
    aboutViewModel: AboutArtistViewModel =
        koinViewModel(
            key = "about_artist_lfm_$artistId",
            parameters = { parametersOf(artistId, artistName) },
        ),
) {
    BackHandler { onBackClick() }

    val info by artistViewModel.artistInfo
    val uiState by aboutViewModel.uiState.collectAsState()
    val galleryState =
        rememberCarouselState {
            uiState.lastFmData
                ?.photos
                .orEmpty()
                .size
        }
    val context = LocalContext.current
    val imageLoader: ImageLoader = koinInject()
    val galleryImageSize = with(LocalDensity.current) { 220.dp.roundToPx() }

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
                            contentDescription = stringResource(R.string.back),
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
                // Error state - content couldn't load at all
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
                                title = stringResource(R.string.could_not_load_info),
                                bodyText = stringResource(R.string.lastfm_profile_hint),
                                artistName = artistName,
                            )
                        }
                    }
                }
            }

            else -> {
                val photos = uiState.lastFmData?.photos.orEmpty()
                val tags = uiState.lastFmData?.tags.orEmpty()
                val lastFmSummary = uiState.lastFmData?.summary
                val lastFmListeners = uiState.lastFmData?.listeners

                val description = info?.description?.takeIf { it.isNotBlank() } ?: lastFmSummary
                val monthlyListeners = info?.monthlyListeners?.takeIf { it.isNotBlank() } ?: lastFmListeners
                LaunchedEffect(photos, galleryImageSize, imageLoader, context) {
                    if (photos.size <= 1) return@LaunchedEffect
                    val prefetched = mutableSetOf<String>()
                    snapshotFlow {
                        val startIndex = galleryState.currentItem + 1
                        startIndex to photos.drop(startIndex).take(GALLERY_PREFETCH_COUNT)
                    }.distinctUntilChanged()
                        .collectLatest { (startIndex, urls) ->
                            val newUrls = urls.filter(prefetched::add)
                            Timber.d(
                                "AboutArtist: carousel item=%d preloading start=%d count=%d",
                                startIndex - 1,
                                startIndex,
                                newUrls.size,
                            )
                            newUrls.forEach { url ->
                                imageLoader.enqueue(
                                    ImageRequest
                                        .Builder(context)
                                        .data(url)
                                        .size(galleryImageSize, galleryImageSize)
                                        .build(),
                                )
                            }
                        }
                }
                // Strip the label text if the API already includes it (e.g. "71.5M monthly audience")
                val listenerNumber =
                    monthlyListeners
                        ?.replace(Regex("\\s*monthly (listeners?|audience)\\s*$", RegexOption.IGNORE_CASE), "")
                        ?.trim()
                        ?.takeIf { it.isNotBlank() }
                val expandedListeners = listenerNumber?.let { expandAbbreviatedNumber(it) }

                LazyColumn(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(padding),
                    contentPadding = PaddingValues(bottom = 32.dp),
                ) {
                    // Image gallery - falls back to YT thumbnail when no Last.fm photos
                    val heroImage = photos.firstOrNull() ?: info?.thumbnail
                    if (!heroImage.isNullOrBlank()) {
                        item(key = "gallery") {
                            if (photos.size <= 1) {
                                // Single image (or fallback YT): show as large hero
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
                            } else {
                                HorizontalCenteredHeroCarousel(
                                    state = galleryState,
                                    minSmallItemWidth = 32.dp,
                                    maxSmallItemWidth = 32.dp,
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    itemSpacing = 12.dp,
                                    modifier =
                                        Modifier
                                            .padding(top = 8.dp)
                                            .fillMaxWidth()
                                            .height(220.dp),
                                ) { index ->
                                    AsyncImage(
                                        url = photos[index],
                                        contentDescription = null,
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .height(220.dp)
                                                .maskClip(RoundedCornerShape(16.dp)),
                                        contentScale = ContentScale.Crop,
                                    )
                                }
                            }
                        }
                    }

                    // Stats row (listeners + subscribers side by side)
                    val subscribers = info?.subscribers
                    val hasListeners = Settings.shared.showMonthlyListeners && !expandedListeners.isNullOrBlank()
                    val hasSubscribers = Settings.shared.showArtistSubscriberCount && !subscribers.isNullOrBlank()
                    if (hasListeners || hasSubscribers) {
                        item(key = "stats") {
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .padding(top = 24.dp),
                                horizontalArrangement = Arrangement.spacedBy(32.dp),
                            ) {
                                if (hasListeners) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = expandedListeners.orEmpty(),
                                            style = MaterialTheme.typography.headlineMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = stringResource(R.string.artist_monthly_audience),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                if (hasSubscribers) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = subscribers.orEmpty(),
                                            style = MaterialTheme.typography.headlineMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = stringResource(R.string.subscribers),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Description / Bio
                    if (!description.isNullOrBlank()) {
                        item(key = "description") {
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .padding(top = 24.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.about),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(Modifier.height(12.dp))
                                ExpandableText(
                                    text = description,
                                    collapsedMaxLines = 6,
                                    showMoreText = stringResource(R.string.show_more),
                                    showLessText = stringResource(R.string.show_less),
                                )
                            }
                        }
                    }

                    // Tags
                    if (tags.isNotEmpty()) {
                        item(key = "tags") {
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .padding(top = 24.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.genres),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(Modifier.height(12.dp))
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

                    // View count
                    val viewCount = info?.viewCount
                    if (!viewCount.isNullOrBlank()) {
                        item(key = "views") {
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .padding(top = 24.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.total_views),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(Modifier.height(12.dp))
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

                    // Show "no bio" hint when description is missing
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
                                    title = stringResource(R.string.no_bio_title),
                                    bodyText = stringResource(R.string.no_bio_hint),
                                    artistName = artistName,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val GALLERY_PREFETCH_COUNT = 10

/**
 * Expands abbreviated numbers like "500K" to "500,000" or "1.2M" to "1,200,000".
 * If the input is already a full number or can't be parsed, returns the original string.
 */
private fun expandAbbreviatedNumber(input: String): String {
    val trimmed = input.trim()
    val match = Regex("^([\\d,.]+)\\s*([KkMmBb])$").matchEntire(trimmed) ?: return trimmed
    val number = match.groupValues[1].replace(",", "").toDoubleOrNull() ?: return trimmed
    val multiplier =
        when (match.groupValues[2].uppercase()) {
            "K" -> 1_000
            "M" -> 1_000_000
            "B" -> 1_000_000_000
            else -> return trimmed
        }
    val expanded = (number * multiplier).toLong()
    return "%,d".format(expanded)
}

@Composable
private fun LastfmHintCard(
    title: String,
    bodyText: String,
    artistName: String,
) {
    val context = LocalContext.current
    val lastfmUrl = "https://www.last.fm/music/${artistName.replace(" ", "+")}"
    val linkText = stringResource(R.string.lastfm_link_text)
    val hintColor = MaterialTheme.colorScheme.onSurfaceVariant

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
            val annotatedText =
                buildAnnotatedString {
                    val linkStart = bodyText.indexOf(linkText)
                    if (linkStart < 0) {
                        append(bodyText)
                    } else {
                        append(bodyText.substring(0, linkStart))
                        withLink(
                            LinkAnnotation.Clickable("URL") {
                                val intent = Intent(Intent.ACTION_VIEW, lastfmUrl.toUri())
                                if (!context.startActivitySafely(intent)) {
                                    Timber.w("AboutArtist: unable to open Last.fm profile")
                                }
                            },
                        ) {
                            withStyle(
                                SpanStyle(
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium,
                                ),
                            ) {
                                append(linkText)
                            }
                        }
                        append(bodyText.substring(linkStart + linkText.length))
                    }
                }
            Text(
                text = annotatedText,
                style = MaterialTheme.typography.bodyMedium.copy(color = hintColor),
            )
        }
    }
}
