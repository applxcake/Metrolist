package com.metrolist.android.ui.components

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.carousel.CarouselItemScope
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.HorizontalUncontainedCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun M3MultiBrowseCarousel(
    itemCount: Int,
    modifier: Modifier = Modifier,
    preferredItemWidth: Dp,
    itemSpacing: Dp = 8.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
    itemContent: @Composable CarouselItemScope.(index: Int) -> Unit,
) {
    HorizontalMultiBrowseCarousel(
        state = rememberCarouselState { itemCount },
        modifier = modifier.focusGroup(),
        preferredItemWidth = preferredItemWidth,
        itemSpacing = itemSpacing,
        contentPadding = contentPadding.withNonZeroHorizontalInsets(),
        content = itemContent,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun M3UncontainedCarousel(
    itemCount: Int,
    modifier: Modifier = Modifier,
    itemWidth: Dp,
    itemSpacing: Dp = 8.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
    itemContent: @Composable CarouselItemScope.(index: Int) -> Unit,
) {
    HorizontalUncontainedCarousel(
        state = rememberCarouselState { itemCount },
        modifier = modifier.focusGroup(),
        itemWidth = itemWidth,
        itemSpacing = itemSpacing,
        contentPadding = contentPadding.withNonZeroHorizontalInsets(),
        content = itemContent,
    )
}

@Composable
private fun PaddingValues.withNonZeroHorizontalInsets(): PaddingValues {
    val layoutDirection = LocalLayoutDirection.current
    val left = calculateLeftPadding(layoutDirection)
    val right = calculateRightPadding(layoutDirection)
    val start = if (layoutDirection == LayoutDirection.Ltr) left else right
    val end = if (layoutDirection == LayoutDirection.Ltr) right else left

    // Zero shift distance can leave Material3's two-step strategy with one interpolation point.
    return PaddingValues(
        start = if (start == 0.dp) 1.dp else start,
        top = calculateTopPadding(),
        end = if (end == 0.dp) 1.dp else end,
        bottom = calculateBottomPadding(),
    )
}
