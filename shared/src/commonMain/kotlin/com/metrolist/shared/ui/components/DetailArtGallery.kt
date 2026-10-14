package com.metrolist.shared.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.components.images.AsyncImage
import kotlinx.coroutines.flow.distinctUntilChanged
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

data class DetailGalleryItem(
    val id: String,
    val title: String,
    val thumbnail: String?,
    val cover: DrawableResource? = null,
)

@Composable
fun DetailArtGallery(
    items: List<DetailGalleryItem>,
    selectedId: String?,
    modifier: Modifier = Modifier,
    onItemSelected: (DetailGalleryItem) -> Unit = {},
) {
    val selectedIndex = remember(items, selectedId) { items.indexOfFirst { it.id == selectedId } }
    val pagerState = rememberPagerState(initialPage = selectedIndex.coerceAtLeast(0), pageCount = { items.size.coerceAtLeast(1) })
    val latestSelection by rememberUpdatedState(onItemSelected)

    // One effect serializes external selection and user paging, so scrollToPage cannot select the old page back.
    LaunchedEffect(items, selectedId) {
        if (selectedIndex < 0) return@LaunchedEffect
        if (pagerState.currentPage != selectedIndex) pagerState.scrollToPage(selectedIndex)
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                items.getOrNull(page)?.takeIf { it.id != selectedId }?.let(latestSelection)
            }
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth().padding(top = 8.dp)) {
        val isLandscape = maxWidth > 600.dp
        // Same margins as the cover of the album and playlist headers; the neighbouring page peeks in beside it.
        val pageWidth = (maxWidth - CollectionHeaderHorizontalPadding * 2).coerceAtLeast(220.dp)
        val coverShape = collectionCoverShape()

        // On desktop/landscape, we cap the size of the gallery items
        val pageSize =
            if (isLandscape) {
                minOf(pageWidth, 400.dp)
            } else {
                pageWidth
            }

        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = (maxWidth - pageSize) / 2),
            pageSpacing = 16.dp,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
        ) { page ->
            val item = items.getOrNull(page)
            val itemModifier =
                Modifier
                    .size(pageSize)
                    .clip(coverShape)
                    .semantics { selected = item?.id == selectedId }
                    .clickable(enabled = item != null && item.id != selectedId) {
                        item?.let(onItemSelected)
                    }

            if (item?.cover != null) {
                Image(
                    painterResource(item.cover),
                    contentDescription = item.title,
                    modifier = itemModifier,
                    contentScale = ContentScale.Crop,
                )
            } else if (item?.thumbnail.isNullOrBlank()) {
                Box(
                    modifier = itemModifier.background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = item?.title.orEmpty(),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    )
                }
            } else {
                AsyncImage(
                    url = item.thumbnail,
                    contentDescription = item.title,
                    modifier = itemModifier,
                    contentScale = ContentScale.Crop,
                )
            }
        }
    }
}
