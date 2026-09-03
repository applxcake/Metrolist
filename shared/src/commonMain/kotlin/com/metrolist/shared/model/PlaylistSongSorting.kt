package com.metrolist.shared.model

enum class PlaylistSongSort(
    val label: String,
) {
    DATE_ADDED("Date added"),
    TITLE("Title"),
    ARTIST("Artist"),
    ALBUM("Album"),
    DURATION("Duration"),
    YEAR("Year"),
}

enum class SortDirection {
    ASCENDING,
    DESCENDING,
}

fun List<SongItem>.sortedForPlaylist(
    sort: PlaylistSongSort,
    direction: SortDirection,
): List<SongItem> {
    if (sort == PlaylistSongSort.DATE_ADDED) {
        return if (direction == SortDirection.ASCENDING) this else asReversed()
    }

    val valueComparator =
        Comparator<SongItem> { left, right ->
            val result =
                when (sort) {
                    PlaylistSongSort.TITLE -> {
                        left.title.lowercase().compareTo(right.title.lowercase())
                    }

                    PlaylistSongSort.ARTIST -> {
                        left.artists
                            .joinToString { it.name }
                            .lowercase()
                            .compareTo(right.artists.joinToString { it.name }.lowercase())
                    }

                    PlaylistSongSort.ALBUM -> {
                        compareNullable(left.album?.name?.lowercase(), right.album?.name?.lowercase(), direction)
                    }

                    PlaylistSongSort.DURATION -> {
                        compareNullable(left.duration, right.duration, direction)
                    }

                    PlaylistSongSort.YEAR -> {
                        compareNullable(left.year, right.year, direction)
                    }

                    PlaylistSongSort.DATE_ADDED -> {
                        0
                    }
                }
            if (sort in setOf(PlaylistSongSort.TITLE, PlaylistSongSort.ARTIST) && direction == SortDirection.DESCENDING) -result else result
        }
    return withIndex()
        .sortedWith { left, right ->
            valueComparator.compare(left.value, right.value).takeIf { it != 0 }
                ?: left.index.compareTo(right.index)
        }.map { it.value }
}

private fun <T : Comparable<T>> compareNullable(
    left: T?,
    right: T?,
    direction: SortDirection,
): Int =
    when {
        left == null && right == null -> 0
        left == null -> 1
        right == null -> -1
        else -> left.compareTo(right).let { if (direction == SortDirection.ASCENDING) it else -it }
    }

fun List<SongItem>.filterForPlaylistSearch(query: String): List<SongItem> {
    val term = query.trim()
    if (term.isEmpty()) return this
    return filter { song ->
        song.title.contains(term, ignoreCase = true) ||
            song.artists.any { it.name.contains(term, ignoreCase = true) } ||
            song.album?.name?.contains(term, ignoreCase = true) == true
    }
}

fun List<SongItem>.filterForSearch(query: String): List<SongItem> = filterForPlaylistSearch(query)

fun SongItem.playlistOccurrenceKey(fallbackIndex: Int): String = playlistSetVideoId ?: "$id@$fallbackIndex"

fun SongItem.playlistLazyItemKey(index: Int): String = "${playlistSetVideoId ?: id}@$index"
