package com.metrolist.desktop.ui.components

import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

internal fun fullscreenArtworkSize(
    availableWidth: Int,
    availableHeight: Int,
    controlsHeight: Int,
    aspectRatio: Float,
): IntSize {
    val height = (availableHeight - controlsHeight).coerceAtLeast(0)
    val width = minOf(availableWidth, (height * aspectRatio).roundToInt())
    return IntSize(width, (width / aspectRatio).roundToInt().coerceAtMost(height))
}
