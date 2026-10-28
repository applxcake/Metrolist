package com.metrolist.shared.model

enum class PlaylistSongSort {
    DATE_ADDED,
    TITLE,
    ARTIST,
    ALBUM,
    DURATION,
    YEAR,
    ORIGINAL,
}

enum class SortDirection {
    ASCENDING,
    DESCENDING,
}

fun PlaylistSongSort.allowsReordering(): Boolean = this == PlaylistSongSort.ORIGINAL

fun List<SongItem>.sortedForPlaylist(
    sort: PlaylistSongSort,
    direction: SortDirection,
    dateAddedOrder: SortDirection = SortDirection.ASCENDING,
): List<SongItem> {
    if (sort == PlaylistSongSort.ORIGINAL) return this
    if (sort == PlaylistSongSort.DATE_ADDED) {
        if (dateAddedOrder == SortDirection.ASCENDING && all { it.playlistAddedOrder != null }) {
            return if (direction ==
                SortDirection.ASCENDING
            ) {
                sortedBy { it.playlistAddedOrder }
            } else {
                sortedByDescending { it.playlistAddedOrder }
            }
        }
        return if (direction == dateAddedOrder) this else asReversed()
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

                    PlaylistSongSort.ORIGINAL, PlaylistSongSort.DATE_ADDED -> {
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

// YouTube likes and the persisted local snapshot put newly liked songs first.
fun List<SongItem>.sortedForLikedPlaylist(
    sort: PlaylistSongSort,
    direction: SortDirection,
): List<SongItem> = sortedForPlaylist(sort, direction, dateAddedOrder = SortDirection.DESCENDING)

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
        song.matchesSongQuery(term)
    }
}

fun List<SongItem>.playlistSearchIndices(query: String): List<Int> {
    val matches = filterForPlaylistSearch(query).toSet()
    return indices.filter { this[it] in matches }
}

// Make items searchable
fun YTItem.searchableText(): String =
    when (this) {
        is SongItem -> {
            buildString {
                append(title)
                artists.forEach { append(' ').append(it.name) }
                album?.name?.let { append(' ').append(it) }
            }
        }

        is AlbumItem -> {
            buildString {
                append(title)
                artists.forEach { append(' ').append(it.name) }
            }
        }

        is ArtistItem -> {
            title
        }

        is PlaylistItem -> {
            buildString {
                append(title)
                author?.let { append(' ').append(it) }
            }
        }

        is PodcastItem -> {
            buildString {
                append(title)
                author?.let { append(' ').append(it) }
            }
        }

        is EpisodeItem -> {
            buildString {
                append(title)
                author?.name?.let { append(' ').append(it) }
            }
        }

        is BrowseItem -> {
            buildString {
                append(title)
                subtitle?.let { append(' ').append(it) }
            }
        }
    }

fun List<YTItem>.filterForLibrarySearch(query: String): List<YTItem> {
    val term = query.trim()
    if (term.isEmpty()) return this
    return filter { it.searchableText().contains(term, ignoreCase = true) }
}

fun albumLibraryKey(id: String): String = "album:$id"

fun artistLibraryKey(id: String): String = "artist:$id"

fun playlistLibraryKey(id: String): String = "playlist:${id.removePrefix("VL")}"

fun podcastLibraryKey(id: String): String = "podcast:$id"

/** Stable library key for a collection, used to match content-search results back to library items. */
fun YTItem.librarySearchKey(): String =
    when (this) {
        is AlbumItem -> albumLibraryKey(id)
        is ArtistItem -> artistLibraryKey(id)
        is BrowseItem -> "browse:$id"
        is EpisodeItem -> "episode:$id"
        is PlaylistItem -> playlistLibraryKey(id)
        is PodcastItem -> podcastLibraryKey(id)
        is SongItem -> "song:$id"
    }

fun SongItem.playlistOccurrenceKey(fallbackIndex: Int): String =
    playlistSetVideoId ?: playlistLocalMappingId?.let { "local:$it" } ?: "$id@$fallbackIndex"

fun List<SongItem>.playlistLazyItemKeys(): List<String> {
    val occurrences = mutableMapOf<String, Int>()
    return map { song ->
        val identity = song.playlistSetVideoId ?: song.playlistLocalMappingId?.let { "local:$it" } ?: song.id
        val occurrence = occurrences[identity] ?: 0
        occurrences[identity] = occurrence + 1
        "playlist_song:$identity@$occurrence"
    }
}
