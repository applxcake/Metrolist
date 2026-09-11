package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable

class MusicQueue {
    private val _items = MutableStateFlow<List<SongItem>>(emptyList())
    val items: StateFlow<List<SongItem>> = _items.asStateFlow()
    val songs: StateFlow<List<SongItem>> = items

    private val _currentIndex = MutableStateFlow(-1)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    private var originalItems = emptyList<SongItem>()
    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()
    var isShuffled: Boolean
        get() = _shuffleEnabled.value
        private set(value) {
            _shuffleEnabled.value = value
        }

    fun snapshot(): MusicQueueSnapshot =
        MusicQueueSnapshot(
            displayedItems = _items.value,
            originalItems = originalItems,
            currentIndex = _currentIndex.value,
            isShuffled = isShuffled,
        )

    fun restore(snapshot: MusicQueueSnapshot) {
        val displayed = snapshot.displayedItems
        val canonical = snapshot.originalItems.takeIf { it.hasSameOccurrencesAs(displayed) } ?: displayed
        _items.value = displayed
        originalItems = canonical
        _currentIndex.value =
            if (displayed.isEmpty()) {
                -1
            } else {
                snapshot.currentIndex.coerceIn(-1, displayed.lastIndex)
            }
        isShuffled = snapshot.isShuffled && displayed.isNotEmpty()
    }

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

    fun next(): SongItem? = getNext()

    fun getPrevious(): SongItem? {
        val prevIdx = _currentIndex.value - 1
        return if (prevIdx >= 0) {
            _currentIndex.value = prevIdx
            _items.value[prevIdx]
        } else {
            null
        }
    }

    fun previous(): SongItem? = getPrevious()

    fun currentItem(): SongItem? {
        val idx = _currentIndex.value
        return if (idx in _items.value.indices) _items.value[idx] else null
    }

    fun currentSong(): SongItem? = currentItem()

    fun updateCurrentDuration(
        durationSeconds: Long,
        expectedSong: SongItem? = currentItem(),
    ): SongItem? {
        if (durationSeconds <= 0L) return null
        val index = _currentIndex.value
        val current = _items.value.getOrNull(index) ?: return null
        if (current !== expectedSong || (current.duration ?: 0L) > 0L) return null

        val updated = current.copy(duration = durationSeconds)
        _items.value = _items.value.toMutableList().apply { this[index] = updated }
        val originalIndex =
            originalItems.indexOfFirst { it === current }.takeIf { it >= 0 }
                ?: originalItems.indexOf(current)
        if (originalIndex >= 0) {
            originalItems = originalItems.toMutableList().apply { this[originalIndex] = updated }
        }
        return updated
    }

    fun replaceCurrent(song: SongItem): SongItem? {
        val index = _currentIndex.value
        val current = _items.value.getOrNull(index) ?: return null
        _items.value = _items.value.toMutableList().apply { this[index] = song }
        val originalIndex =
            originalItems.indexOfFirst { it === current }.takeIf { it >= 0 }
                ?: originalItems.indexOf(current)
        if (originalIndex >= 0) {
            originalItems = originalItems.toMutableList().apply { this[originalIndex] = song }
        }
        return current
    }

    fun skipTo(index: Int): SongItem? {
        if (index in _items.value.indices) {
            _currentIndex.value = index
            return _items.value[index]
        }
        return null
    }

    fun addToQueue(
        songs: List<SongItem>,
        preventDuplicates: Boolean = false,
        insertIndex: Int? = null,
    ) {
        if (preventDuplicates) removeSongs(songs.mapTo(mutableSetOf()) { it.id }, keepCurrent = true)
        val currentId = currentItem()?.id
        val newSongs = if (preventDuplicates) songs.distinctBy { it.id }.filterNot { it.id == currentId } else songs
        if (newSongs.isNotEmpty()) {
            if (insertIndex != null) {
                val insertAt = insertIndex.coerceIn(0, _items.value.size)
                val current = _items.value.toMutableList()
                current.addAll(insertAt, newSongs)
                _items.value = current
                val curIdx = _currentIndex.value
                if (curIdx >= 0 && insertAt <= curIdx) {
                    _currentIndex.value = curIdx + newSongs.size
                }
                if (isShuffled) {
                    originalItems += newSongs
                } else {
                    originalItems = originalItems.toMutableList().apply { addAll(insertAt.coerceIn(0, size), newSongs) }
                }
            } else {
                _items.value += newSongs
                originalItems += newSongs
            }
        }
    }

    fun addToQueue(
        song: SongItem,
        preventDuplicates: Boolean = false,
        insertIndex: Int? = null,
    ) = addToQueue(listOf(song), preventDuplicates, insertIndex)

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
            if (isShuffled) {
                originalItems += newSongs
            } else {
                originalItems = originalItems.toMutableList().apply { addAll(insertAt.coerceIn(0, size), newSongs) }
            }
        }
    }

    fun playNext(
        song: SongItem,
        preventDuplicates: Boolean = false,
    ) = playNext(listOf(song), preventDuplicates)

    fun move(
        from: Int,
        to: Int,
        updatedItem: SongItem? = null,
    ) {
        val currentItems = _items.value
        if (from !in currentItems.indices || to !in currentItems.indices) return
        if (from == to && updatedItem == null) return

        val mutableItems = currentItems.toMutableList()
        val movedItem = updatedItem ?: mutableItems[from]
        if (from != to) {
            mutableItems.removeAt(from)
            mutableItems.add(to, movedItem)
        } else {
            mutableItems[from] = movedItem
        }
        _items.value = mutableItems

        val curIdx = _currentIndex.value
        if (curIdx >= 0 && from != to) {
            _currentIndex.value =
                when {
                    curIdx == from -> to
                    from < curIdx && to >= curIdx -> curIdx - 1
                    from > curIdx && to <= curIdx -> curIdx + 1
                    else -> curIdx
                }
        }

        if (!isShuffled) {
            val mutableOriginal = originalItems.toMutableList()
            if (from in mutableOriginal.indices && to in mutableOriginal.indices) {
                val origMoved = updatedItem ?: mutableOriginal[from]
                if (from != to) {
                    mutableOriginal.removeAt(from)
                    mutableOriginal.add(to, origMoved)
                } else {
                    mutableOriginal[from] = origMoved
                }
                originalItems = mutableOriginal
            }
        } else if (updatedItem != null) {
            originalItems = originalItems.map { if (it.id == updatedItem.id) updatedItem else it }
        }
    }

    fun updateItems(updates: Map<Int, SongItem>) {
        if (updates.isEmpty()) return
        val currentItems = _items.value
        val mutableItems = currentItems.toMutableList()
        var changed = false
        updates.forEach { (index, item) ->
            if (index in mutableItems.indices && mutableItems[index] != item) {
                mutableItems[index] = item
                changed = true
            }
        }
        if (!changed) return
        _items.value = mutableItems

        if (!isShuffled) {
            val mutableOriginal = originalItems.toMutableList()
            updates.forEach { (index, item) ->
                if (index in mutableOriginal.indices) {
                    mutableOriginal[index] = item
                }
            }
            originalItems = mutableOriginal
        } else {
            val updateMap = updates.values.associateBy { it.id }
            originalItems = originalItems.map { updateMap[it.id] ?: it }
        }
    }

    fun replaceUpcomingQueue(songs: List<SongItem>) {
        val currentIdx = _currentIndex.value
        val currentItems = _items.value
        val prefix =
            if (currentIdx in currentItems.indices) {
                currentItems.take(currentIdx + 1)
            } else {
                emptyList()
            }
        val updated = prefix + songs
        _items.value = updated
        originalItems =
            if (isShuffled) {
                val origPrefix =
                    if (currentIdx in currentItems.indices) {
                        val currentSong = currentItems[currentIdx]
                        val origIdx =
                            originalItems.indexOfFirst { it === currentSong }.takeIf { it >= 0 }
                                ?: originalItems.indexOf(currentSong)
                        if (origIdx >= 0) originalItems.take(origIdx + 1) else originalItems
                    } else {
                        emptyList()
                    }
                origPrefix + songs
            } else {
                updated
            }
    }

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
        return QueueRemoval(removed, removedOriginalItems, previousCurrentIndex, _currentIndex.value, isShuffled)
    }

    fun removeQueueItem(index: Int) {
        removeAt(setOf(index))
    }

    fun restore(removal: QueueRemoval) {
        val sameShuffleMode = isShuffled == removal.wasShuffled
        val restored = _items.value.toMutableList()
        val currentIndexBeforeRestore = _currentIndex.value
        var shiftedCurrentIndex = currentIndexBeforeRestore
        val displayedItems = if (!isShuffled && !sameShuffleMode) removal.originalItems else removal.items
        displayedItems.sortedBy { it.index }.forEach { entry ->
            val insertionIndex = entry.index.coerceIn(0, restored.size)
            restored.add(insertionIndex, entry.song)
            if (insertionIndex <= shiftedCurrentIndex) shiftedCurrentIndex++
        }
        _items.value = restored
        _currentIndex.value =
            if (sameShuffleMode && currentIndexBeforeRestore == removal.currentIndexAfterRemoval) {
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

        val previousItems = _items.value
        val currentIndex = _currentIndex.value
        val current = currentItem()
        val retainedIndices =
            previousItems.indices.filter { index ->
                val song = previousItems[index]
                song.id !in songIds || (keepCurrent && index == currentIndex)
            }
        if (retainedIndices.size == previousItems.size) return

        val currentOriginalIndex =
            current?.let { item ->
                originalItems.indexOfFirst { it === item }.takeIf { it >= 0 }
                    ?: originalItems.indexOfOccurrence(
                        item,
                        previousItems.take(currentIndex + 1).count { it == item },
                    )
            }

        _items.value = retainedIndices.map(previousItems::get)
        _currentIndex.value = retainedIndices.indexOf(currentIndex)
        originalItems =
            originalItems.filterIndexed { index, song ->
                song.id !in songIds || (keepCurrent && index == currentOriginalIndex)
            }
    }

    fun restoreShuffleMode(enabled: Boolean) {
        isShuffled = enabled && _items.value.isNotEmpty()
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

private fun <T> List<T>.indexOfOccurrence(
    value: T,
    occurrence: Int,
): Int {
    if (occurrence <= 0) return -1
    var seen = 0
    forEachIndexed { index, item ->
        if (item == value && ++seen == occurrence) return index
    }
    return -1
}

private fun <T> List<T>.hasSameOccurrencesAs(other: List<T>): Boolean =
    size == other.size && groupingBy { it }.eachCount() == other.groupingBy { it }.eachCount()

@Serializable
data class MusicQueueSnapshot(
    val displayedItems: List<SongItem> = emptyList(),
    val originalItems: List<SongItem> = emptyList(),
    val currentIndex: Int = -1,
    val isShuffled: Boolean = false,
)

data class IndexedQueueItem(
    val index: Int,
    val song: SongItem,
)

data class QueueRemoval(
    val items: List<IndexedQueueItem>,
    val originalItems: List<IndexedQueueItem>,
    val previousCurrentIndex: Int,
    val currentIndexAfterRemoval: Int,
    val wasShuffled: Boolean,
)
