package com.metrolist.android.ui.player

internal fun shouldEnableArtworkSwipe(
    enabled: Boolean,
    isTv: Boolean,
    touchExplorationEnabled: Boolean,
): Boolean = enabled && !isTv && !touchExplorationEnabled

internal fun artworkSwipeThresholdPx(
    widthPx: Float,
    sensitivity: Float,
): Float = widthPx * (0.42f - sensitivity.coerceIn(0f, 100f) * 0.0024f)
