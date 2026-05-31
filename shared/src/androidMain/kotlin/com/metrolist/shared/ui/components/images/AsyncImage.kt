package com.metrolist.shared.ui.components.images

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage as CoilAsyncImage

@Composable
actual fun AsyncImage(
    url: String?,
    modifier: Modifier,
    contentDescription: String?,
    contentScale: ContentScale,
    shape: Shape?
) {
    CoilAsyncImage(
        model = url,
        contentDescription = contentDescription,
        modifier = if (shape != null) modifier.clip(shape) else modifier,
        contentScale = contentScale
    )
}
