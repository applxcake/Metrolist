package com.metrolist.desktop.state

import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.playback.MusicQueue
import com.metrolist.shared.playback.MusicQueueSnapshot
import kotlinx.serialization.Serializable

@Serializable
data class PersistedPlaybackState(
    val queue: MusicQueueSnapshot,
    val positionMs: Long = 0L,
    val repeatMode: RepeatMode = RepeatMode.OFF,
)

internal fun MusicQueueSnapshot.forRestore(rememberShuffle: Boolean): MusicQueueSnapshot {
    val normalized = MusicQueue().also { it.restore(this) }.snapshot()
    if (rememberShuffle || !normalized.isShuffled) return normalized

    val current = normalized.displayedItems.getOrNull(normalized.currentIndex) ?: return normalized
    val occurrence = normalized.displayedItems.take(normalized.currentIndex + 1).count { it == current }
    val canonicalItems = normalized.originalItems.ifEmpty { normalized.displayedItems }
    return normalized.copy(
        displayedItems = canonicalItems,
        currentIndex = canonicalItems.indexOfOccurrence(current, occurrence),
        originalItems = canonicalItems,
        isShuffled = false,
    )
}

private fun <T> List<T>.indexOfOccurrence(
    value: T,
    occurrence: Int,
): Int {
    var seen = 0
    forEachIndexed { index, item ->
        if (item == value && ++seen == occurrence) return index
    }
    return indexOf(value).coerceAtLeast(0)
}
