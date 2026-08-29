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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.browse
import com.metrolist.shared.generated.resources.nothing_to_show
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.model.BrowsePageData
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.SectionTitle
import com.metrolist.shared.ui.components.YTGridItem
import com.metrolist.shared.ui.components.YTListItem
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowseContent(
    page: BrowsePageData,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    onBackClick: (() -> Unit)?,
    onItemClick: (YTItem, List<SongItem>) -> Unit,
    onItemLongClick: (YTItem) -> Unit,
    onSectionClick: (HomeSection) -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = page.title,
    hasMore: Boolean = page.continuation != null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    error: String? = null,
    onRetry: () -> Unit = {},
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val layoutDirection = LocalLayoutDirection.current
    Scaffold(
        modifier = modifier,
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(
                        title.orEmpty().ifBlank { stringResource(Res.string.browse) },
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    if (onBackClick != null) {
                        FilledTonalIconButton(onClick = onBackClick) {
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
                bottom = scaffoldPadding.calculateBottomPadding() + contentPadding.calculateBottomPadding(),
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
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    ContainedLoadingIndicator()
                }
            }

            page.sections.all { it.items.isEmpty() } -> {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(Res.string.nothing_to_show),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            else -> {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    if (maxWidth < 600.dp) {
                        CompactBrowseGrid(
                            page = page,
                            padding = padding,
                            layoutDirection = layoutDirection,
                            isLoadingMore = isLoadingMore,
                            hasMore = hasMore,
                            onItemClick = onItemClick,
                            onItemLongClick = onItemLongClick,
                            onLoadMore = onLoadMore,
                        )
                    } else {
                        WideBrowseList(
                            page = page,
                            padding = padding,
                            isLoadingMore = isLoadingMore,
                            hasMore = hasMore,
                            onItemClick = onItemClick,
                            onItemLongClick = onItemLongClick,
                            onSectionClick = onSectionClick,
                            onLoadMore = onLoadMore,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactBrowseGrid(
    page: BrowsePageData,
    padding: PaddingValues,
    layoutDirection: androidx.compose.ui.unit.LayoutDirection,
    isLoadingMore: Boolean,
    hasMore: Boolean,
    onItemClick: (YTItem, List<SongItem>) -> Unit,
    onItemLongClick: (YTItem) -> Unit,
    onLoadMore: () -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(140.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(
                start = padding.calculateLeftPadding(layoutDirection) + 16.dp,
                top = padding.calculateTopPadding() + 16.dp,
                end = padding.calculateRightPadding(layoutDirection) + 16.dp,
                bottom = padding.calculateBottomPadding() + 16.dp,
            ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        page.sections.forEachIndexed { sectionIndex, section ->
            val songs = section.items.filterIsInstance<SongItem>()
            if (page.sections.size > 1 && section.title.isNotBlank()) {
                item(key = "section_${sectionIndex}_title", span = { GridItemSpan(maxLineSpan) }) {
                    Text(section.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
            itemsIndexed(section.items, key = { index, item -> browseItemKey(sectionIndex, index, item) }) { _, item ->
                YTGridItem(
                    item = item,
                    onClick = { onItemClick(item, songs) },
                    onLongClick = { onItemLongClick(item) },
                    onShowMenu = onItemLongClick,
                    modifier = Modifier.fillMaxWidth(),
                    imageShape = RoundedCornerShape(12.dp),
                    fillWidth = true,
                )
            }
        }
        if (isLoadingMore || hasMore) {
            item(key = "browse_more", span = { GridItemSpan(maxLineSpan) }) {
                LoadMore(isLoadingMore, hasMore, onLoadMore)
            }
        }
    }
}

@Composable
private fun WideBrowseList(
    page: BrowsePageData,
    padding: PaddingValues,
    isLoadingMore: Boolean,
    hasMore: Boolean,
    onItemClick: (YTItem, List<SongItem>) -> Unit,
    onItemLongClick: (YTItem) -> Unit,
    onSectionClick: (HomeSection) -> Unit,
    onLoadMore: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = padding,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        page.sections.forEachIndexed { sectionIndex, section ->
            if (section.items.isEmpty()) return@forEachIndexed
            val songs = section.items.filterIsInstance<SongItem>()
            item(key = "section_$sectionIndex") {
                Column(Modifier.fillMaxWidth().widthIn(max = 1400.dp).padding(vertical = 12.dp)) {
                    if (section.title.isNotBlank() && (page.sections.size > 1 || page.title.isNullOrBlank())) {
                        SectionTitle(
                            title = section.title,
                            onClick = if (section.browseId != null) ({ onSectionClick(section) }) else null,
                            modifier = Modifier.padding(horizontal = 24.dp),
                        )
                    }
                    if (section.isListStyle || section.items.all { it is SongItem }) {
                        Column(Modifier.padding(horizontal = 24.dp)) {
                            section.items.forEach { item ->
                                YTListItem(
                                    item = item,
                                    onClick = { onItemClick(item, songs) },
                                    onShowMenu = { onItemLongClick(item) },
                                )
                            }
                        }
                    } else {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            itemsIndexed(section.items, key = { index, item -> browseItemKey(sectionIndex, index, item) }) { _, item ->
                                YTGridItem(
                                    item = item,
                                    onClick = { onItemClick(item, songs) },
                                    onLongClick = { onItemLongClick(item) },
                                    onShowMenu = onItemLongClick,
                                    imageSize = 180.dp,
                                    modifier = Modifier.width(190.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        if (isLoadingMore || hasMore) {
            item(key = "browse_more") { LoadMore(isLoadingMore, hasMore, onLoadMore) }
        }
        item(key = "browse_bottom_space") { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun LoadMore(
    isLoadingMore: Boolean,
    hasMore: Boolean,
    onLoadMore: () -> Unit,
) {
    if (hasMore && !isLoadingMore) LaunchedEffect(Unit) { onLoadMore() }
    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        if (isLoadingMore) ContainedLoadingIndicator()
    }
}

private fun browseItemKey(
    sectionIndex: Int,
    itemIndex: Int,
    item: YTItem,
): String = "${sectionIndex}_${item.id}_$itemIndex"
