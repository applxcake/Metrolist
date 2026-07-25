package com.metrolist.android.playback

internal fun <T, R> buildQueueInSourceOrder(
    sourceItems: List<T>,
    resolvedIndex: Int,
    resolvedItem: R,
    placeholder: (T) -> R,
): List<R> = sourceItems.mapIndexed { index, item -> if (index == resolvedIndex) resolvedItem else placeholder(item) }

internal fun recommendationPrefetchCount(
    initializeFullMix: Boolean,
    availableRecommendations: Int,
): Int = if (initializeFullMix) availableRecommendations.coerceAtLeast(0) else 1

internal fun shouldReloadRecommendations(
    hasRecommendations: Boolean,
    isBootstrapActive: Boolean,
): Boolean = !hasRecommendations && !isBootstrapActive
