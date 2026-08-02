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

internal fun shouldExpandQueue(
    finite: Boolean?,
    transientMix: Boolean,
    hasRecommendationSource: Boolean,
): Boolean = finite != true && (transientMix || hasRecommendationSource)

internal fun isCurrentQueueSession(
    expectedSessionId: Long,
    currentSessionId: Long,
): Boolean = expectedSessionId == currentSessionId

internal fun shouldResumeEndedQueue(
    sessionIsCurrent: Boolean,
    recommendationAppended: Boolean,
    nextIndex: Int,
): Boolean = sessionIsCurrent && recommendationAppended && nextIndex >= 0

internal fun canCommitEndedQueueRecovery(
    sessionIsCurrent: Boolean,
    playerIsCurrent: Boolean,
    nextIndex: Int,
    mediaItemCount: Int,
): Boolean = sessionIsCurrent && playerIsCurrent && nextIndex in 0 until mediaItemCount
