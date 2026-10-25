package com.metrolist.shared.playback

internal fun pendingQueueReorder(
    originalEntryKeys: List<Long>,
    reorderedEntryKeys: List<Long>,
    movingEntryKey: Long,
): Pair<Long, Long>? {
    val from = originalEntryKeys.indexOf(movingEntryKey)
    val to = reorderedEntryKeys.indexOf(movingEntryKey)
    if (from < 0 || to !in originalEntryKeys.indices || from == to) return null
    return movingEntryKey to originalEntryKeys[to]
}
