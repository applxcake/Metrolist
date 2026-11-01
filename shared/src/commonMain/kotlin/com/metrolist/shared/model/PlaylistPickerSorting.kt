package com.metrolist.shared.model

import com.metrolist.shared.constants.PlaylistSortType

fun <T, D : Comparable<D>> List<T>.sortedForPlaylistPicker(
    sort: PlaylistSortType,
    direction: SortDirection,
    name: (T) -> String,
    addedAt: (T) -> D?,
    lastUpdated: (T) -> D?,
    songCount: (T) -> Int?,
): List<T> =
    when (sort) {
        PlaylistSortType.NAME -> sortedByKnownValue(direction) { name(it).lowercase() }
        PlaylistSortType.CREATE_DATE -> sortedByKnownValue(direction, addedAt)
        PlaylistSortType.LAST_UPDATED -> sortedByKnownValue(direction, lastUpdated)
        PlaylistSortType.SONG_COUNT -> sortedByKnownValue(direction, songCount)
    }

private fun <T, V : Comparable<V>> List<T>.sortedByKnownValue(
    direction: SortDirection,
    value: (T) -> V?,
): List<T> =
    sortedWith { first, second ->
        val left = value(first)
        val right = value(second)
        // Remote playlists can lack metadata; keep those last in either direction and preserve ties.
        when {
            left == null && right == null -> 0
            left == null -> 1
            right == null -> -1
            direction == SortDirection.ASCENDING -> left.compareTo(right)
            else -> right.compareTo(left)
        }
    }
