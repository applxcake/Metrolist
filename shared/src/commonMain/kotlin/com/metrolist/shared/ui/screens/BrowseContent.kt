package com.metrolist.shared.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TwoRowsTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.browse
import com.metrolist.shared.generated.resources.loading
import com.metrolist.shared.generated.resources.nothing_to_show
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.BrowsePageData
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.GenreCard
import com.metrolist.shared.ui.components.images.ImageLoadingPlaceholder
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BrowseContent(
    page: BrowsePageData,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    onBackClick: (() -> Unit)?,
    onItemClick: (YTItem, List<SongItem>) -> Unit,
    onItemLongClick: ((YTItem) -> Unit)?,
    onSectionClick: (HomeSection) -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = page.title,
    hasMore: Boolean = page.continuation != null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    error: String? = null,
    onRetry: () -> Unit = {},
    loadMoreError: String? = null,
    onLoadMoreRetry: () -> Unit = onLoadMore,
    onPlayAlbum: ((AlbumItem) -> Unit)? = null,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val layoutDirection = LocalLayoutDirection.current
    val categoriesOnly =
        page.sections.any { it.items.isNotEmpty() } && page.sections.all { section -> section.items.all { it is BrowseItem } }
    val shuffleLabel = stringResource(Res.string.shuffle)
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TwoRowsTopAppBar(
                expandedHeight = 128.dp,
                title = { expanded ->
                    Text(
                        title.orEmpty().ifBlank { stringResource(Res.string.browse) },
                        style = if (expanded) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier =
                            if (expanded) {
                                Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (categoriesOnly) {
                                            Modifier.padding(end = 8.dp).background(
                                                MaterialTheme.colorScheme.surfaceContainerLow,
                                                RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                                            )
                                        } else {
                                            Modifier
                                        },
                                    ).padding(horizontal = if (categoriesOnly) 6.dp else 0.dp, vertical = 16.dp)
                            } else {
                                Modifier
                            },
                    )
                },
                navigationIcon = {
                    if (onBackClick != null) {
                        IconButton(onClick = onBackClick) {
                            Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.back))
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { scaffoldPadding ->
        val padding =
            PaddingValues(
                start = contentPadding.calculateLeftPadding(layoutDirection),
                top = scaffoldPadding.calculateTopPadding() + contentPadding.calculateTopPadding(),
                end = contentPadding.calculateRightPadding(layoutDirection),
                bottom = scaffoldPadding.calculateBottomPadding() + contentPadding.calculateBottomPadding() + 16.dp,
            )
        when {
            error != null && page.sections.isEmpty() -> {
                Column(
                    Modifier.fillMaxSize().padding(padding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(error, color = MaterialTheme.colorScheme.error)
                    Button(onClick = onRetry) { Text(stringResource(Res.string.retry)) }
                }
            }

            isLoading && page.sections.isEmpty() -> {
                val loadingLabel = stringResource(Res.string.loading)
                LazyColumn(
                    Modifier.fillMaxSize().semantics { contentDescription = loadingLabel },
                    contentPadding = padding,
                    userScrollEnabled = false,
                ) {
                    items(3) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ImageLoadingPlaceholder(Modifier.fillMaxWidth(0.55f).height(28.dp).clip(RoundedCornerShape(4.dp)))
                            repeat(4) {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    ImageLoadingPlaceholder(Modifier.size(48.dp).clip(RoundedCornerShape(4.dp)))
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ImageLoadingPlaceholder(Modifier.fillMaxWidth(0.8f).height(16.dp))
                                        ImageLoadingPlaceholder(Modifier.fillMaxWidth(0.5f).height(12.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            page.sections.all { it.items.isEmpty() } && !hasMore && !isLoadingMore -> {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    Text(stringResource(Res.string.nothing_to_show), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            else -> {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val isWide = maxWidth > 840.dp
                    LazyColumn(
                        Modifier.fillMaxSize().then(
                            if (categoriesOnly) {
                                Modifier
                                    .padding(
                                        horizontal = 16.dp,
                                    ).background(MaterialTheme.colorScheme.surfaceContainerLow)
                            } else {
                                Modifier
                            },
                        ),
                        contentPadding = padding,
                    ) {
                        if (categoriesOnly) {
                            item(key = "browse_divider") {
                                HorizontalDivider(Modifier.padding(horizontal = 30.dp, vertical = 16.dp))
                            }
                        }
                        page.sections.forEachIndexed { sectionIndex, section ->
                            if (section.items.isEmpty()) return@forEachIndexed
                            val songs = section.items.toPlayableSongs()
                            if (section.items.all { it is BrowseItem }) {
                                item(key = "section_${sectionIndex}_title") {
                                    Text(
                                        section.title,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Normal,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier =
                                            Modifier
                                                .padding(
                                                    horizontal = if (categoriesOnly) 6.dp else 22.dp,
                                                ).padding(top = 15.dp, bottom = 10.dp),
                                    )
                                }
                                section.items.chunked(2).forEachIndexed { row, items ->
                                    item(key = "section_${sectionIndex}_row_$row") {
                                        Row(
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(
                                                    horizontal = if (categoriesOnly) 6.dp else 22.dp,
                                                ).padding(bottom = if (row == (section.items.size - 1) / 2) 0.dp else 3.dp),
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            items.forEachIndexed { column, item ->
                                                val lastRow = row == (section.items.size - 1) / 2
                                                GenreCard(
                                                    title = item.title,
                                                    onClick = { onItemClick(item, songs) },
                                                    shape =
                                                        RoundedCornerShape(
                                                            topStart = if (row == 0 && column == 0) 12.dp else 5.dp,
                                                            topEnd = if (row == 0 && column == items.lastIndex) 12.dp else 5.dp,
                                                            bottomStart = if (lastRow && column == 0) 12.dp else 5.dp,
                                                            bottomEnd = if (lastRow && column == items.lastIndex) 12.dp else 5.dp,
                                                        ),
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                            if (items.size == 1) Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            } else {
                                item(key = "section_$sectionIndex") {
                                    Box(Modifier.padding(vertical = 8.dp)) {
                                        DefaultHomeShelf(
                                            shelf = section.toBrowseShelf(sectionIndex),
                                            shuffleLabel = shuffleLabel,
                                            onItemClick = { item ->
                                                if (item is BrowseItem && item.id == section.browseId &&
                                                    item.params == section.params
                                                ) {
                                                    onSectionClick(section)
                                                } else {
                                                    onItemClick(item, songs)
                                                }
                                            },
                                            onItemLongClick = onItemLongClick,
                                            onShuffleSongs = null,
                                            onLibraryClick = null,
                                            onSpeedDialItemLongClick = null,
                                            onSpeedDialItemSecondaryClick = null,
                                            onPlayAlbum = onPlayAlbum,
                                            isWide = isWide,
                                        )
                                    }
                                }
                            }
                        }
                        if (isLoadingMore || hasMore) {
                            item(key = "browse_more") { LoadMore(isLoadingMore, hasMore, loadMoreError, onLoadMore, onLoadMoreRetry) }
                        }
                    }
                }
            }
        }
    }
}

internal fun HomeSection.toBrowseShelf(index: Int) =
    HomeShelf(
        key = "browse_$index",
        title = title,
        items = items,
        style = HomeShelfStyle.SONG_GRID,
        rows = if (isListStyle || items.all { it is SongItem || it is EpisodeItem }) 4 else 2,
        headerAction = if (browseId != null) HomeShelfHeaderAction.BROWSE else HomeShelfHeaderAction.NONE,
        browseId = browseId,
        params = params,
    )

@Composable
private fun LoadMore(
    isLoadingMore: Boolean,
    hasMore: Boolean,
    error: String?,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
) {
    if (hasMore && !isLoadingMore && error == null) LaunchedEffect(Unit) { onLoadMore() }
    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        when {
            isLoadingMore -> ContainedLoadingIndicator()
            error != null -> Button(onClick = onRetry) { Text(stringResource(Res.string.retry)) }
        }
    }
}

internal fun List<YTItem>.toPlayableSongs() =
    mapNotNull { item ->
        when (item) {
            is SongItem -> item
            is EpisodeItem -> item.toSongItem()
            else -> null
        }
    }
