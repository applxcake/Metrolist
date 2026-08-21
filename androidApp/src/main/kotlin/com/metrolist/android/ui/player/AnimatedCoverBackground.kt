package com.metrolist.android.ui.player

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter

@Composable
fun AnimatedCoverBackground(
    coverUrl: String?,
    modifier: Modifier = Modifier,
    onReady: ((Boolean) -> Unit)? = null,
) {
    val painter =
        rememberAsyncImagePainter(
            model = coverUrl,
            contentScale = ContentScale.Crop,
        )
    val state by painter.state.collectAsState()

    LaunchedEffect(state) {
        if (state is AsyncImagePainter.State.Success) {
            onReady?.invoke(true)
        } else if (state is AsyncImagePainter.State.Error) {
            onReady?.invoke(false)
        }
    }

    if (coverUrl == null) return

    Image(
        painter = painter,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.alpha(if (state is AsyncImagePainter.State.Success) 1f else 0f),
    )
}
