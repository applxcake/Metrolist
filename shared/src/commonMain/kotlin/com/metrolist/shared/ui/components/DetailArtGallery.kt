package com.metrolist.shared.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
    val pagerState = rememberPagerState(pageCount = { items.size.coerceAtLeast(1) })

    LaunchedEffect(selectedId, items) {
        val selectedIndex = items.indexOfFirst { it.id == selectedId }
        if (selectedIndex >= 0 && selectedIndex != pagerState.currentPage) {
            pagerState.scrollToPage(selectedIndex)
        }
    }

    LaunchedEffect(pagerState.settledPage, items, selectedId) {
        val currentSelectedId = selectedId ?: return@LaunchedEffect
        if (items.none { it.id == currentSelectedId }) return@LaunchedEffect

        val item = items.getOrNull(pagerState.settledPage)
        if (item != null && item.id != currentSelectedId) {
            onItemSelected(item)
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val isLandscape = maxWidth > 600.dp
        val pageWidth = (maxWidth - 72.dp).coerceAtLeast(220.dp)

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
                    .clip(RoundedCornerShape(22.dp))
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

// Helper to make sized box easier
private fun Modifier.size(size: androidx.compose.ui.unit.Dp): Modifier = this.width(size).height(size)
