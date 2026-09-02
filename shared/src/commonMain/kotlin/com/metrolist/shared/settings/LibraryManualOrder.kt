package com.metrolist.shared.settings

import com.metrolist.shared.model.YTItem

fun orderLibraryItems(
    items: List<YTItem>,
    storedOrder: String,
): List<YTItem> {
    val positions =
        normalizedLibraryOrder(items.map { HiddenLibraryItem.from(it).key }, storedOrder).withIndex().associate {
            it.value to
                it.index
        }
    return items.withIndex().sortedBy { positions[HiddenLibraryItem.from(it.value).key] ?: Int.MAX_VALUE }.map { it.value }
}

fun swapLibraryItems(
    items: List<YTItem>,
    storedOrder: String,
    first: HiddenLibraryItemKey,
    second: HiddenLibraryItemKey,
): String = swapLibraryOrder(items.map { HiddenLibraryItem.from(it).key }, storedOrder, first, second)

internal fun swapLibraryOrder(
    available: List<HiddenLibraryItemKey>,
    storedOrder: String,
    first: HiddenLibraryItemKey,
    second: HiddenLibraryItemKey,
): String =
    encodeLibraryOrder(
        normalizedLibraryOrder(available, storedOrder).toMutableList().apply {
            val firstIndex = indexOf(first)
            val secondIndex = indexOf(second)
            if (firstIndex >= 0 && secondIndex >= 0) {
                this[firstIndex] = second
                this[secondIndex] = first
            }
        },
    )

internal fun normalizedLibraryOrder(
    available: List<HiddenLibraryItemKey>,
    storedOrder: String,
): List<HiddenLibraryItemKey> {
    val availableKeys = available.toSet()
    val stored = decodeLibraryOrder(storedOrder).filterTo(mutableListOf()) { it in availableKeys }
    return (stored + available.filterNot(stored.toSet()::contains)).distinct()
}

private fun encodeLibraryOrder(keys: List<HiddenLibraryItemKey>): String = keys.joinToString("\n") { "${it.type.name}:${it.id}" }

private fun decodeLibraryOrder(value: String): List<HiddenLibraryItemKey> =
    value
        .lineSequence()
        .mapNotNull { line ->
            val separator = line.indexOf(':')
            if (separator <= 0) return@mapNotNull null
            val type = runCatching { HiddenLibraryItemType.valueOf(line.substring(0, separator)) }.getOrNull()
            type?.let { HiddenLibraryItemKey(it, line.substring(separator + 1)) }
        }.toList()
