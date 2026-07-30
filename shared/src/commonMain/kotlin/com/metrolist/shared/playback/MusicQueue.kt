package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class MusicQueue {
    private val _items = MutableStateFlow<List<SongItem>>(emptyList())
    val items = _items.asStateFlow()

    private val _currentIndex = MutableStateFlow(-1)
    val currentIndex = _currentIndex.asStateFlow()

    private var originalItems = emptyList<SongItem>()
    var isShuffled = false
        private set

    fun setQueue(
        songs: List<SongItem>,
        startIndex: Int = 0,
    ) {
        originalItems = songs
        _items.value = songs
        _currentIndex.value = startIndex
        isShuffled = false
    }

    fun peekNext(): SongItem? {
        val nextIdx = _currentIndex.value + 1
        return _items.value.getOrNull(nextIdx)
    }

    fun getNext(): SongItem? {
        val nextIdx = _currentIndex.value + 1
        return if (nextIdx < _items.value.size) {
            _currentIndex.value = nextIdx
            _items.value[nextIdx]
        } else {
            null
        }
    }

    fun getPrevious(): SongItem? {
        val prevIdx = _currentIndex.value - 1
        return if (prevIdx >= 0) {
            _currentIndex.value = prevIdx
            _items.value[prevIdx]
        } else {
            null
        }
    }

    fun currentItem(): SongItem? {
        val idx = _currentIndex.value
        return if (idx in _items.value.indices) _items.value[idx] else null
    }

    fun addToQueue(
        songs: List<SongItem>,
        preventDuplicates: Boolean = false,
    ) {
        if (preventDuplicates) removeSongs(songs.mapTo(mutableSetOf()) { it.id }, keepCurrent = true)
        val currentId = currentItem()?.id
        val newSongs = if (preventDuplicates) songs.distinctBy { it.id }.filterNot { it.id == currentId } else songs
        if (newSongs.isNotEmpty()) {
            _items.value += newSongs
            if (originalItems.isNotEmpty()) originalItems = originalItems + newSongs
        }
    }

    fun addToQueue(
        song: SongItem,
        preventDuplicates: Boolean = false,
    ) = addToQueue(listOf(song), preventDuplicates)

    fun playNext(
        songs: List<SongItem>,
        preventDuplicates: Boolean = false,
    ) {
        if (preventDuplicates) removeSongs(songs.mapTo(mutableSetOf()) { it.id }, keepCurrent = true)
        val insertAt = (_currentIndex.value + 1).coerceAtLeast(0)
        val current = _items.value.toMutableList()
        val currentId = currentItem()?.id
        val newSongs = if (preventDuplicates) songs.distinctBy { it.id }.filterNot { it.id == currentId } else songs
        if (newSongs.isNotEmpty()) {
            current.addAll(insertAt, newSongs)
            _items.value = current
        }
    }

    fun playNext(
        song: SongItem,
        preventDuplicates: Boolean = false,
    ) = playNext(listOf(song), preventDuplicates)

    fun removeAt(indices: Set<Int>): QueueRemoval? {
        val validIndices = indices.filter { it in _items.value.indices }.sorted()
        if (validIndices.isEmpty()) return null

        val previousItems = _items.value
        val previousCurrentIndex = _currentIndex.value
        val previousOriginalItems = originalItems
        val removed = validIndices.map { IndexedQueueItem(it, previousItems[it]) }
        val removedSet = validIndices.toSet()
        val updatedOriginalItems = previousOriginalItems.toMutableList()
        val removedOriginalItems =
            removed.mapNotNull { entry ->
                val matchingIndex =
                    updatedOriginalItems.indexOfFirst { it === entry.song }.takeIf { it >= 0 }
                        ?: updatedOriginalItems.indexOf(entry.song)
                matchingIndex.takeIf { it >= 0 }?.let { index ->
                    IndexedQueueItem(index, updatedOriginalItems.removeAt(index))
                }
            }
        _items.value = previousItems.filterIndexed { index, _ -> index !in removedSet }
        _currentIndex.value =
            when {
                previousCurrentIndex < 0 -> -1
                previousCurrentIndex in removedSet -> previousCurrentIndex.coerceAtMost(_items.value.lastIndex)
                else -> previousCurrentIndex - validIndices.count { it < previousCurrentIndex }
            }
        originalItems = if (isShuffled) updatedOriginalItems else _items.value
        return QueueRemoval(removed, removedOriginalItems, previousCurrentIndex, _currentIndex.value)
    }

    fun restore(removal: QueueRemoval) {
        val restored = _items.value.toMutableList()
        val currentIndexBeforeRestore = _currentIndex.value
        var shiftedCurrentIndex = currentIndexBeforeRestore
        removal.items.sortedBy { it.index }.forEach { entry ->
            val insertionIndex = entry.index.coerceIn(0, restored.size)
            restored.add(insertionIndex, entry.song)
            if (insertionIndex <= shiftedCurrentIndex) shiftedCurrentIndex++
        }
        _items.value = restored
        _currentIndex.value =
            if (currentIndexBeforeRestore == removal.currentIndexAfterRemoval) {
                removal.previousCurrentIndex
            } else {
                shiftedCurrentIndex
            }.coerceIn(-1, restored.lastIndex)
        val restoredOriginalItems = originalItems.toMutableList()
        removal.originalItems.sortedBy { it.index }.forEach { entry ->
            restoredOriginalItems.add(entry.index.coerceIn(0, restoredOriginalItems.size), entry.song)
        }
        originalItems = restoredOriginalItems
    }

    fun removeSongs(
        songIds: Set<String>,
        keepCurrent: Boolean = true,
    ) {
        if (songIds.isEmpty()) return

        val currentIndex = _currentIndex.value
        val current = currentItem()
        val updated =
            _items.value.filterIndexed { index, song ->
                song.id !in songIds || (keepCurrent && index == currentIndex)
            }
        if (updated.size == _items.value.size) return

        _items.value = updated
        _currentIndex.value = current?.let { updated.indexOfFirst { song -> song.id == it.id } } ?: -1
        originalItems = _items.value
    }

    fun toggleShuffle() {
        isShuffled = !isShuffled
        if (isShuffled) {
            val current = currentItem()
            val shuffled = originalItems.shuffled().toMutableList()
            if (current != null) {
                shuffled.remove(current)
                shuffled.add(0, current)
            }
            _items.value = shuffled
            _currentIndex.value = 0
        } else {
            val current = currentItem()
            _items.value = originalItems
            _currentIndex.value = if (current != null) originalItems.indexOf(current) else -1
        }
    }
}

data class IndexedQueueItem(
    val index: Int,
    val song: SongItem,
)

data class QueueRemoval(
    val items: List<IndexedQueueItem>,
    val originalItems: List<IndexedQueueItem>,
    val previousCurrentIndex: Int,
    val currentIndexAfterRemoval: Int,
)
