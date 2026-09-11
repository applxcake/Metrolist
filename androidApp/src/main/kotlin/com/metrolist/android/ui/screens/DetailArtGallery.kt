package com.metrolist.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalIsTv
import com.metrolist.android.ui.tv.RequestTvFocus
import com.metrolist.android.ui.tv.tvFocusHighlight
import com.metrolist.shared.ui.components.images.AsyncImage
import kotlinx.coroutines.launch

data class DetailGalleryItem(
    val id: String,
    val title: String,
    val thumbnail: String?,
)

@Composable
fun DetailArtGallery(
    items: List<DetailGalleryItem>,
    selectedId: String?,
    modifier: Modifier = Modifier,
    onItemSelected: (DetailGalleryItem) -> Unit = {},
) {
    val pagerState = rememberPagerState(pageCount = { items.size.coerceAtLeast(1) })
    val isTv = LocalIsTv.current
    val focusRequester = androidx.compose.runtime.remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val windowSize = LocalWindowInfo.current.containerSize
    val windowHeight = with(LocalDensity.current) { windowSize.height.toDp() }
    val isLandscape = windowSize.width > windowSize.height
    RequestTvFocus(focusRequester, enabled = items.isNotEmpty())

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
        val pageWidth = (maxWidth - 72.dp).coerceAtLeast(220.dp)
        val pageSize =
            if (isLandscape) {
                minOf(pageWidth, windowHeight * 0.72f)
            } else {
                pageWidth
            }

        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 36.dp),
            pageSpacing = 10.dp,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .selectableGroup()
                    .focusRequester(focusRequester)
                    .tvFocusHighlight(RoundedCornerShape(22.dp), bringIntoView = false)
                    .onPreviewKeyEvent { event ->
                        if (!isTv || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        val target =
                            when (event.key) {
                                Key.DirectionLeft -> {
                                    pagerState.currentPage - 1
                                }

                                Key.DirectionRight -> {
                                    pagerState.currentPage + 1
                                }

                                Key.Enter, Key.NumPadEnter, Key.DirectionCenter -> {
                                    items.getOrNull(pagerState.currentPage)?.let(onItemSelected)
                                    return@onPreviewKeyEvent true
                                }

                                else -> {
                                    return@onPreviewKeyEvent false
                                }
                            }.coerceIn(0, items.lastIndex.coerceAtLeast(0))
                        if (target == pagerState.currentPage) return@onPreviewKeyEvent false
                        scope.launch { pagerState.animateScrollToPage(target) }
                        true
                    }.focusable(enabled = isTv),
        ) { page ->
            val item = items.getOrNull(page)
            val itemModifier =
                Modifier
                    .width(pageSize)
                    .height(pageSize)
                    .clip(RoundedCornerShape(22.dp))
                    .semantics { selected = item?.id == selectedId }
                    .clickable(enabled = !isTv && item != null && item.id != selectedId) {
                        item?.let(onItemSelected)
                    }

            if (item?.thumbnail.isNullOrBlank()) {
                Box(
                    modifier = itemModifier.background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = item?.title.orEmpty(),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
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
