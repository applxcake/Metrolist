package com.metrolist.shared.model

enum class CollectionSort {
    NEWEST,
    OLDEST,
    TITLE,
    ARTIST,
    SIZE,
    LAST_USED,
}

data class CollectionMeta(
    val timestamp: Long,
    val fileSize: Long,
    val lastAccessed: Long? = null,
)

fun List<SongItem>.presentCollection(
    query: String,
    sort: CollectionSort,
    meta: (SongItem) -> CollectionMeta?,
): List<SongItem> {
    val normalized = query.trim()
    val filtered =
        if (normalized.isEmpty()) {
            this
        } else {
            filter { song ->
                song.title.contains(normalized, ignoreCase = true) ||
                    song.artists.any { it.name.contains(normalized, ignoreCase = true) } ||
                    song.album?.name?.contains(normalized, ignoreCase = true) == true
            }
        }
    return when (sort) {
        CollectionSort.NEWEST -> {
            filtered.sortedByDescending { meta(it)?.timestamp ?: 0L }
        }

        CollectionSort.OLDEST -> {
            filtered.sortedBy { meta(it)?.timestamp ?: Long.MAX_VALUE }
        }

        CollectionSort.TITLE -> {
            filtered.sortedBy { it.title.lowercase() }
        }

        CollectionSort.ARTIST -> {
            filtered.sortedBy {
                it.artists
                    .firstOrNull()
                    ?.name
                    ?.lowercase()
                    .orEmpty()
            }
        }

        CollectionSort.SIZE -> {
            filtered.sortedByDescending { meta(it)?.fileSize ?: 0L }
        }

        CollectionSort.LAST_USED -> {
            filtered.sortedByDescending { meta(it)?.lastAccessed ?: 0L }
        }
    }
}
