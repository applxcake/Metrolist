/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.components.AutoPlaylistThumbnail as SharedAutoPlaylistThumbnail

@Composable
fun AutoPlaylistThumbnail(
    iconIdentifier: String?,
    @Suppress("UNUSED_PARAMETER") colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
    size: Dp = 160.dp,
) {
    SharedAutoPlaylistThumbnail(
        iconIdentifier = iconIdentifier,
        modifier = modifier.size(size),
        shape = RoundedCornerShape(12.dp),
    )
}
