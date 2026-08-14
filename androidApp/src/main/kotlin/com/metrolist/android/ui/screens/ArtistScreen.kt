@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)

package com.metrolist.android.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalIsTv
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.R
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.component.toLinkSegments
import com.metrolist.android.ui.components.ErrorBox
import com.metrolist.android.ui.components.SongMetadataRow
import com.metrolist.android.ui.components.handleItemClick
import com.metrolist.android.ui.menu.ArtistMenu
import com.metrolist.android.ui.menu.SongMenu
import com.metrolist.android.ui.tv.RequestTvFocus
import com.metrolist.android.ui.tv.tvFocusHighlight
import com.metrolist.android.ui.utils.resize
import com.metrolist.android.utils.startActivitySafely
import com.metrolist.android.viewmodels.ArtistViewModel
import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalInnerTube
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ArtistScreen(
    artistId: String,
    viewModel: ArtistViewModel =
        koinViewModel(
            key = artistId,
            parameters = { parametersOf(artistId) },
        ),
    onNavigateToAlbum: (String, List<AlbumItem>) -> Unit = { _, _ -> },
    onNavigateToPlaylist: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToPodcast: (String) -> Unit = {},
    onNavigateToBrowse: (String, String?, String) -> Unit = { _, _, _ -> },
    onNavigateToAboutArtist: (String, String) -> Unit = { _, _ -> },
    onBackClick: () -> Unit = {},
) {
    val playerConnection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()
    var isRefreshing by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val resources = LocalResources.current
    val isTv = LocalIsTv.current
    val lazyListState = rememberLazyListState()
    val pullToRefreshState = rememberPullToRefreshState()
    val info by viewModel.artistInfo
    val sections by viewModel.sections
    val sectionBrowseIds by viewModel.sectionBrowseIds
    var selectedMenuSong by remember { mutableStateOf<SongItem?>(null) }
    var showArtistMenu by remember { mutableStateOf(false) }
    val artistSongs =
        remember(sections) {
            sections.values
                .flatten()
                .filterIsInstance<SongItem>()
                .distinctBy { it.id }
        }

    // Fetch Last.fm data directly for the About card (image + bio fallback)
    var lastFmPhotoUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var lastFmBio by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(info?.title) {
        val artistName = info?.title ?: return@LaunchedEffect
        withContext(Dispatchers.Default) {
            try {
                val client = GlobalInnerTube.client

                // Try getArtistInfo first (gives photo + bio)
                val artistInfo = LastFM.getArtistInfo(client, artistName)

                if (artistInfo != null) {
                    // Extract photo from API
                    val images = artistInfo["image"]?.jsonArray
                    val rawImageUrls =
                        images
                            ?.mapNotNull { it.jsonObject["#text"]?.jsonPrimitive?.contentOrNull }
                            ?: emptyList()
                    val photo =
                        rawImageUrls
                            .filter { it.isNotBlank() && !it.contains("2a96cbd8b46e442fc41c2b86b821562f") }
                            .lastOrNull()
                            ?.replace(Regex("i/u/[a-zA-Z0-9]+/"), "i/u/ar0/")

                    // Extract bio, strip HTML tags
                    val bioSummary =
                        artistInfo["bio"]
                            ?.jsonObject
                            ?.get("summary")
                            ?.jsonPrimitive
                            ?.contentOrNull
                    val strippedBio =
                        bioSummary
                            ?.replace(Regex("<[^>]+>"), "")
                            ?.replace(Regex("\\s*Read more on Last\\.fm\\s*$"), "")
                            ?.trim()
                            ?.ifBlank { null }

                    withContext(Dispatchers.Main) {
                        if (photo != null) lastFmPhotoUrl = photo
                        if (strippedBio != null) lastFmBio = strippedBio
                    }
                }

                // If no photo or bio from API, fall back to scraping the artist page
                if (lastFmPhotoUrl == null || lastFmBio == null) {
                    val scraped =
                        try {
                            LastFM.scrapeArtistPage(client, artistName)
                        } catch (_: Exception) {
                            LastFM.ScrapedArtistPage()
                        }
                    withContext(Dispatchers.Main) {
                        if (lastFmPhotoUrl == null) {
                            val scrapedPhoto = scraped.galleryPhotos.firstOrNull()
                            if (scrapedPhoto != null) {
                                lastFmPhotoUrl = scrapedPhoto
                            }
                        }
                        val bio = scraped.bio
                        if (lastFmBio == null && bio != null) {
                            lastFmBio = bio
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    BackHandler {
        onBackClick()
    }

    val transparentAppBar by remember {
        derivedStateOf {
            // Adjust threshold: scroll past banner (380dp) + headline title
            lazyListState.firstVisibleItemIndex == 0 && lazyListState.firstVisibleItemScrollOffset < 650
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            viewModel.isLoading.value -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    ContainedLoadingIndicator()
                }
            }

            !viewModel.isLoading.value && viewModel.errorMessage.value.isNullOrBlank() -> {
                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = {
                        isRefreshing = true
                        viewModel.refresh { isRefreshing = false }
                    },
                    state = pullToRefreshState,
                    indicator = {
                        PullToRefreshDefaults.LoadingIndicator(
                            state = pullToRefreshState,
                            isRefreshing = isRefreshing,
                            modifier = Modifier.align(Alignment.TopCenter),
                        )
                    },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyColumn(
                        state = lazyListState,
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .padding(bottom = LocalMiniPlayerBottomInset.current)
                                .focusGroup()
                                .focusRestorer(),
                    ) {
                        item {
                            ArtistBanner(info)
                        }

                        item {
                            Surface(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .offset(y = (-20).dp),
                                shape =
                                    RoundedCornerShape(
                                        topStart = 20.dp,
                                        topEnd = 20.dp,
                                        bottomStart = 0.dp,
                                        bottomEnd = 0.dp,
                                    ),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp,
                            ) {
                                Column(
                                    modifier = Modifier.padding(top = 16.dp),
                                ) {
                                    ArtistHeaderInfo(info, viewModel)

                                    sections.forEach { (title, items) ->
                                        if (title == "header") return@forEach

                                        when {
                                            title.contains("Latest release", ignoreCase = true) -> {
                                                LatestReleaseSection(
                                                    items = items,
                                                    onItemClick = { item ->
                                                        handleItemClick(
                                                            item,
                                                            { albumId -> onNavigateToAlbum(albumId, emptyList()) },
                                                            onNavigateToArtist,
                                                            onNavigateToPlaylist,
                                                            onNavigateToPodcast,
                                                            playerConnection,
                                                            scope,
                                                        )
                                                    },
                                                )
                                            }

                                            title.contains(
                                                "Songs",
                                                ignoreCase = true,
                                            ) ||
                                                title.contains("Top tracks", ignoreCase = true) -> {
                                                TopTracksSection(
                                                    title = title,
                                                    items = items,
                                                    onItemClick = { item ->
                                                        handleItemClick(
                                                            item,
                                                            { albumId -> onNavigateToAlbum(albumId, emptyList()) },
                                                            onNavigateToArtist,
                                                            onNavigateToPlaylist,
                                                            onNavigateToPodcast,
                                                            playerConnection,
                                                            scope,
                                                        )
                                                    },
                                                    onSongMenuClick = { selectedMenuSong = it },
                                                    onViewAllClick =
                                                        sectionBrowseIds[title]
                                                            ?.let { (browseId, params) ->
                                                                browseId?.let { { onNavigateToBrowse(it, params, title) } }
                                                            },
                                                )
                                            }

                                            title.contains("Fans might also like", ignoreCase = true) ||
                                                title.contains("Similar artists", ignoreCase = true) -> {
                                                SimilarArtistsSection(
                                                    title = title,
                                                    items = items,
                                                    onArtistClick = onNavigateToArtist,
                                                    onViewAllClick = sectionBrowseIds[title]?.first?.let { { onNavigateToArtist(it) } },
                                                )
                                            }

                                            else -> {
                                                val sectionAlbums = items.filterIsInstance<AlbumItem>()
                                                ArtistCarouselSection(
                                                    title = title,
                                                    items = items,
                                                    onItemClick = { item ->
                                                        if (sectionAlbums.isNotEmpty() && item is AlbumItem) {
                                                            onNavigateToAlbum(item.id, sectionAlbums)
                                                        } else {
                                                            handleItemClick(
                                                                item,
                                                                { albumId -> onNavigateToAlbum(albumId, emptyList()) },
                                                                onNavigateToArtist,
                                                                onNavigateToPlaylist,
                                                                onNavigateToPodcast,
                                                                playerConnection,
                                                                scope,
                                                            )
                                                        }
                                                    },
                                                    onViewAllClick =
                                                        sectionBrowseIds[title]
                                                            ?.let { (browseId, params) ->
                                                                browseId?.let { { onNavigateToBrowse(it, params, title) } }
                                                            },
                                                )
                                            }
                                        }
                                    }

                                    info?.let {
                                        ArtistAboutSection(
                                            info = it,
                                            lastFmPhotoUrl = lastFmPhotoUrl,
                                            lastFmBio = lastFmBio,
                                            onAboutClick = {
                                                onNavigateToAboutArtist(artistId, it.title)
                                            },
                                        )
                                    }

                                    Spacer(Modifier.height(32.dp))
                                }
                            }
                        }
                    }
                }
            }

            !viewModel.errorMessage.value.isNullOrBlank() -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(stringResource(R.string.error_occurred))
                    ErrorBox(viewModel.errorMessage.value ?: stringResource(R.string.error_unknown))
                }
            }
        }

        ArtistTopBar(
            title = info?.title ?: "",
            transparent = transparentAppBar,
            onBackClick = onBackClick,
            onShareClick = {
                showArtistMenu = true
            },
            onRefreshClick =
                if (isTv) {
                    {
                        isRefreshing = true
                        viewModel.refresh { isRefreshing = false }
                    }
                } else {
                    null
                },
        )

        if (showArtistMenu && info != null) {
            ArtistMenu(
                artist = info!!,
                onDismiss = { showArtistMenu = false },
                onPlay =
                    artistSongs.takeIf { it.isNotEmpty() }?.let { songs ->
                        { playerConnection?.playQueue(songs, 0, info!!.title) }
                    },
                onShuffle =
                    artistSongs.takeIf { it.isNotEmpty() }?.let { songs ->
                        { playerConnection?.playQueue(songs.shuffled(), 0, info!!.title) }
                    },
                onShare = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(
                        ClipData.newPlainText(resources.getString(R.string.artist_link), "https://music.youtube.com/channel/$artistId"),
                    )
                    Toast.makeText(context, R.string.link_copied, Toast.LENGTH_SHORT).show()
                },
                onPlayNext =
                    artistSongs.takeIf { it.isNotEmpty() }?.let { songs ->
                        { songs.asReversed().forEach { playerConnection?.addToQueue(it, playNext = true) } }
                    },
                onAddToQueue =
                    artistSongs.takeIf { it.isNotEmpty() }?.let { songs ->
                        { songs.forEach { playerConnection?.addToQueue(it) } }
                    },
            )
        }

        selectedMenuSong?.let { song ->
            SongMenu(
                song = song,
                isLiked = SongLikeState.isLiked(song.id),
                onDismiss = { selectedMenuSong = null },
                onPlayNext = { playerConnection?.addToQueue(song, playNext = true) },
                onAddToQueue = { playerConnection?.addToQueue(song) },
                onLike = { SongLikeState.toggleLike(song) },
                onShare = {
                    val shareIntent =
                        Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "https://music.youtube.com/watch?v=${song.id}")
                        }
                    val chooser = Intent.createChooser(shareIntent, resources.getString(R.string.share_song))
                    chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivitySafely(chooser)
                },
                onGoToAlbum = { song.album?.id?.let { onNavigateToAlbum(it, emptyList()) } },
                onGoToArtist = {
                    song.artists
                        .firstOrNull()
                        ?.id
                        ?.let(onNavigateToArtist)
                },
            )
        }
    }
}

@Composable
private fun ArtistBanner(info: ArtistItem?) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(380.dp),
    ) {
        AsyncImage(
            url = (info?.banner ?: info?.thumbnail)?.resize() ?: "",
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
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
                                    Color.Black.copy(alpha = 0.4f),
                                ),
                        ),
                    ),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ArtistTopBar(
    title: String,
    transparent: Boolean,
    onBackClick: () -> Unit,
    onShareClick: () -> Unit,
    onRefreshClick: (() -> Unit)?,
) {
    val backFocusRequester = remember { FocusRequester() }
    RequestTvFocus(backFocusRequester)

    TopAppBar(
        title = {
            if (!transparent) {
                Text(
                    text = title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleLarge,
                )
            }
        },
        navigationIcon = {
            IconButton(
                onClick = onBackClick,
                modifier =
                    Modifier
                        .padding(start = 8.dp)
                        .size(48.dp)
                        .focusRequester(backFocusRequester)
                        .testTag("artist_back")
                        .tvFocusHighlight(CircleShape, scale = 1.08f),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(40.dp)
                            .background(
                                if (transparent) Color.Black.copy(alpha = 0.4f) else Color.Transparent,
                                CircleShape,
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        tint = if (transparent) Color.White else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        },
        actions = {
            if (onRefreshClick != null) {
                IconButton(
                    onClick = onRefreshClick,
                    modifier = Modifier.tvFocusHighlight(CircleShape, scale = 1.08f),
                ) {
                    Icon(
                        MetrolistIcons.Outlined.Refresh,
                        contentDescription = stringResource(R.string.artist_refresh),
                        tint = if (transparent) Color.White else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            IconButton(
                onClick = onShareClick,
                modifier =
                    Modifier
                        .padding(end = 8.dp)
                        .size(48.dp)
                        .tvFocusHighlight(CircleShape, scale = 1.08f),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(40.dp)
                            .background(
                                if (transparent) Color.Black.copy(alpha = 0.4f) else Color.Transparent,
                                CircleShape,
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        MetrolistIcons.Default.MoreVert,
                        contentDescription = stringResource(R.string.artist_menu),
                        tint = if (transparent) Color.White else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        },
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = if (transparent) Color.Transparent else MaterialTheme.colorScheme.surface,
                scrolledContainerColor = MaterialTheme.colorScheme.surface,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                actionIconContentColor = MaterialTheme.colorScheme.onSurface,
            ),
    )
}

@Composable
private fun ArtistHeaderInfo(
    info: ArtistItem?,
    viewModel: ArtistViewModel,
) {
    var isSubscribed by remember(info) {
        mutableStateOf(info?.isSubscribed == true)
    }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
    ) {
        Text(
            text = info?.title ?: stringResource(R.string.unknown),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        val monthlyListeners = info?.monthlyListeners
        if (Settings.shared.showMonthlyListeners && !monthlyListeners.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = monthlyListeners,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(12.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(
                onClick = {
                    val id = info?.id ?: return@FilledTonalButton
                    val subscribe = !isSubscribed
                    viewModel.subscribe(id, subscribe)
                    isSubscribed = subscribe
                },
                modifier =
                    Modifier
                        .heightIn(min = 48.dp)
                        .semantics { selected = isSubscribed },
                shape = RoundedCornerShape(100.dp),
            ) {
                Text(
                    text = stringResource(if (isSubscribed) R.string.subscribed else R.string.subscribe),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (Settings.shared.showArtistSubscriberCount && !info?.subscribers.isNullOrBlank()) {
                Text(
                    text = info.subscribers.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun LatestReleaseSection(
    items: List<YTItem>,
    onItemClick: (YTItem) -> Unit,
) {
    val item = items.firstOrNull() ?: return

    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        Text(
            text = stringResource(R.string.artist_latest_release),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )

        Spacer(Modifier.height(12.dp))

        Surface(
            onClick = { onItemClick(item) },
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(
                    url = item.thumbnail ?: "",
                    contentDescription = null,
                    modifier = Modifier.size(100.dp).clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop,
                )

                Spacer(Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (item is AlbumItem) {
                        val releaseYear = item.year
                        if (!releaseYear.isNullOrEmpty()) {
                            Text(
                                text = releaseYear,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Surface(
                        shape = RoundedCornerShape(100.dp),
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.height(32.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(MetrolistIcons.Default.PlayArrow, null, modifier = Modifier.size(16.dp))
                            Text(stringResource(R.string.play), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun TopTracksSection(
    title: String,
    items: List<YTItem>,
    onItemClick: (YTItem) -> Unit,
    onSongMenuClick: (SongItem) -> Unit,
    onViewAllClick: (() -> Unit)? = null,
) {
    Column {
        ArtistSectionHeader(title = title, onViewAllClick = onViewAllClick)

        items.take(4).forEach { item ->
            if (item is SongItem) {
                ArtistSongListItem(
                    song = item,
                    isLiked = SongLikeState.isLiked(item.id),
                    onClick = { onItemClick(item) },
                    onLikeClick = { SongLikeState.toggleLike(item) },
                    onMenuClick = { onSongMenuClick(item) },
                )
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ArtistSongListItem(
    song: SongItem,
    isLiked: Boolean,
    onClick: () -> Unit,
    onLikeClick: () -> Unit,
    onMenuClick: () -> Unit,
) {
    val likeAction = stringResource(if (isLiked) R.string.unlike else R.string.action_like)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            url = song.thumbnail ?: "",
            contentDescription = null,
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(4.dp)),
            contentScale = ContentScale.Crop,
        )

        Spacer(Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            SongMetadataRow(song)
        }

        IconButton(
            onClick = onLikeClick,
            modifier = Modifier.semantics { selected = isLiked },
        ) {
            Icon(
                if (isLiked) MetrolistIcons.Default.Favorite else MetrolistIcons.Default.FavoriteBorder,
                likeAction,
                modifier = Modifier.size(20.dp),
                tint = if (isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        IconButton(onClick = onMenuClick) {
            Icon(
                MetrolistIcons.Default.MoreVert,
                stringResource(R.string.more_options),
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ArtistCarouselSection(
    title: String,
    items: List<YTItem>,
    onItemClick: (YTItem) -> Unit,
    onViewAllClick: (() -> Unit)? = null,
) {
    Column {
        ArtistSectionHeader(title = title, onViewAllClick = onViewAllClick)

        LazyRow(
            modifier = Modifier.focusGroup().focusRestorer(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items) { item ->
                ArtistGridItem(item = item, onClick = { onItemClick(item) })
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ArtistGridItem(
    item: YTItem,
    onClick: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .width(140.dp)
                .clickable(onClick = onClick),
    ) {
        AsyncImage(
            url = item.thumbnail ?: "",
            contentDescription = null,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(12.dp)),
            contentScale = ContentScale.Crop,
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = item.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        val subtitle =
            when (item) {
                is AlbumItem -> item.year ?: ""
                is SongItem -> item.artists.joinToString { it.name }
                else -> ""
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

@Composable
private fun SimilarArtistsSection(
    title: String,
    items: List<YTItem>,
    onArtistClick: (String) -> Unit,
    onViewAllClick: (() -> Unit)? = null,
) {
    val artistPolygons =
        remember {
            listOf(
                MaterialShapes.Cookie4Sided,
                MaterialShapes.Cookie7Sided,
                MaterialShapes.Cookie9Sided,
                MaterialShapes.Cookie12Sided,
            )
        }

    Column {
        ArtistSectionHeader(title = title, onViewAllClick = onViewAllClick)

        LazyRow(
            modifier = Modifier.focusGroup().focusRestorer(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            itemsIndexed(items) { index, item ->
                val polygon = artistPolygons[index % artistPolygons.size]
                SimilarArtistItem(
                    artist = item,
                    shape = polygon.toShape(),
                    onClick = { onArtistClick(item.id) },
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SimilarArtistItem(
    artist: YTItem,
    shape: Shape,
    onClick: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .width(100.dp)
                .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AsyncImage(
            url = artist.thumbnail ?: "",
            contentDescription = null,
            modifier =
                Modifier
                    .size(100.dp)
                    .clip(shape),
            contentScale = ContentScale.Crop,
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = artist.title,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ArtistAboutSection(
    info: ArtistItem,
    lastFmPhotoUrl: String?,
    lastFmBio: String?,
    onAboutClick: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
    ) {
        Text(
            text = stringResource(R.string.about_artist),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )

        Spacer(Modifier.height(12.dp))

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.clickable(onClick = onAboutClick)) {
                // Large hero image
                val imageUrl = lastFmPhotoUrl ?: info.thumbnail
                if (!imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        url = imageUrl,
                        contentDescription = null,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(250.dp),
                        contentScale = ContentScale.Crop,
                    )
                }

                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = info.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    val monthlyListeners = info.monthlyListeners
                    if (Settings.shared.showMonthlyListeners && !monthlyListeners.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = monthlyListeners,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    // Use YT description, fall back to Last.fm bio
                    val description = info.description?.takeIf { it.isNotBlank() } ?: lastFmBio
                    if (!description.isNullOrBlank()) {
                        Spacer(Modifier.height(12.dp))
                        LinkifiedDescription(
                            text = description,
                            onNavigate = onAboutClick,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.show_more),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LinkifiedDescription(
    text: String,
    onNavigate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val linkColor = MaterialTheme.colorScheme.primary
    val bodyColor = MaterialTheme.colorScheme.onSurfaceVariant

    val annotatedText =
        remember(text, linkColor) {
            buildAnnotatedString {
                val segments = text.toLinkSegments()
                if (segments.isEmpty()) {
                    append(text)
                } else {
                    segments.forEach { segment ->
                        if (segment.url != null) {
                            pushStringAnnotation(tag = "URL", annotation = segment.url)
                            withStyle(SpanStyle(color = linkColor)) {
                                append(segment.text)
                            }
                            pop()
                        } else {
                            append(segment.text)
                        }
                    }
                }
            }
        }

    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    Text(
        text = annotatedText,
        style = MaterialTheme.typography.bodyMedium.copy(color = bodyColor),
        maxLines = 4,
        overflow = TextOverflow.Ellipsis,
        modifier =
            modifier.pointerInput(annotatedText) {
                detectTapGestures { position ->
                    val offset = textLayoutResult?.getOffsetForPosition(position) ?: return@detectTapGestures
                    val link =
                        annotatedText
                            .getStringAnnotations(tag = "URL", start = offset, end = offset)
                            .firstOrNull()
                    if (link != null) {
                        runCatching { uriHandler.openUri(link.item) }
                    } else {
                        onNavigate()
                    }
                }
            },
        onTextLayout = { textLayoutResult = it },
    )
}

@Composable
fun ArtistSectionHeader(
    title: String,
    onViewAllClick: (() -> Unit)? = null,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )

        if (onViewAllClick != null) {
            Surface(
                onClick = onViewAllClick,
                shape = RoundedCornerShape(100.dp),
                color = Color.Transparent,
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Surface(
                        shape = RoundedCornerShape(100.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp, 32.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = MetrolistIcons.Outlined.ChevronRight,
                                contentDescription = stringResource(R.string.view_all),
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }
            }
        }
    }
}
