package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable

data class MusicQueueEntry(
    val key: Long,
    val song: SongItem,
)

data class MusicQueueState(
    val entries: List<MusicQueueEntry> = emptyList(),
    val currentIndex: Int = -1,
)

class MusicQueue {
    // Equal songs still represent distinct queue occurrences.
    private class Entry(
        val key: Long,
        var song: SongItem,
    ) {
        var published = MusicQueueEntry(key, song)

        fun publish(): MusicQueueEntry {
            if (published.song !== song) published = MusicQueueEntry(key, song)
            return published
        }
    }

    var recommendationsSongsOnly: Boolean = false
        private set

    private var nextEntryKey = 0L
    private val _items = MutableStateFlow<List<SongItem>>(emptyList())
    val items: StateFlow<List<SongItem>> = _items.asStateFlow()
    val songs: StateFlow<List<SongItem>> = items

    private val _snapshots = MutableStateFlow(MusicQueueSnapshot())
    val snapshots: StateFlow<MusicQueueSnapshot> = _snapshots.asStateFlow()

    private val _currentIndex = MutableStateFlow(-1)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    private val _state = MutableStateFlow(MusicQueueState())

    /** Queue occurrences and the current index published as one consistent UI snapshot. */
    val state: StateFlow<MusicQueueState> = _state.asStateFlow()

    private var displayedEntries = emptyList<Entry>()
    private var originalEntries = emptyList<Entry>()
    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()
    var isShuffled: Boolean
        get() = _shuffleEnabled.value
        private set(value) {
            _shuffleEnabled.value = value
        }

    fun snapshot(): MusicQueueSnapshot = _snapshots.value

    fun restore(snapshot: MusicQueueSnapshot) {
        val normalized = snapshot.forRestore(true)
        recommendationsSongsOnly = normalized.recommendationsSongsOnly
        originalEntries = normalized.originalItems.map { Entry(nextEntryKey++, it) }
        displayedEntries = normalized.originalIndices.map(originalEntries::get)
        isShuffled = normalized.isShuffled
        publishItems(normalized.currentIndex)
    }

    fun setQueue(
        songs: List<SongItem>,
        startIndex: Int = 0,
        recommendationsSongsOnly: Boolean = false,
    ) {
        this.recommendationsSongsOnly = recommendationsSongsOnly
        originalEntries = songs.map { Entry(nextEntryKey++, it) }
        displayedEntries = originalEntries
        isShuffled = false
        publishItems(startIndex.coerceIn(-1, songs.lastIndex))
    }

    internal fun syncQueue(
        songs: List<SongItem>,
        index: Int,
        persistentShuffle: Boolean,
    ) {
        val current = _items.value
        if (songs.take(current.size) == current) {
            addToQueue(songs.drop(current.size))
            skipTo(index)
        } else {
            val wasShuffled = isShuffled && persistentShuffle
            setQueue(songs, index)
            if (wasShuffled && songs.isNotEmpty()) toggleShuffle()
        }
    }

    fun peekNext(): SongItem? = _items.value.getOrNull(_currentIndex.value + 1)

    fun getNext(): SongItem? = skipTo(_currentIndex.value + 1)

    fun next(): SongItem? = getNext()

    fun getPrevious(): SongItem? = skipTo(_currentIndex.value - 1)

    fun previous(): SongItem? = getPrevious()

    fun currentItem(): SongItem? = _items.value.getOrNull(_currentIndex.value)

    fun currentSong(): SongItem? = currentItem()

    fun updateCurrentDuration(
        durationSeconds: Long,
        expectedSong: SongItem? = currentItem(),
    ): SongItem? {
        if (durationSeconds <= 0L) return null
        val entry = displayedEntries.getOrNull(_currentIndex.value) ?: return null
        // StateFlow can retain an equal published instance after restoring a snapshot.
        val current = currentItem() ?: return null
        if (current !== expectedSong || (current.duration ?: 0L) > 0L) return null
        entry.song = current.copy(duration = durationSeconds)
        publishItems()
        return entry.song
    }

    fun replaceCurrent(song: SongItem): SongItem? {
        val entry = displayedEntries.getOrNull(_currentIndex.value) ?: return null
        val previous = entry.song
        entry.song = song
        publishItems()
        return previous
    }

    fun skipTo(index: Int): SongItem? {
        val song = _items.value.getOrNull(index) ?: return null
        _currentIndex.value = index
        _state.value = _state.value.copy(currentIndex = index)
        publishSnapshot()
        return song
    }

    /** Continuations retain occurrences and canonical order even while shuffled. */
    fun appendPage(songs: List<SongItem>) {
        if (songs.isEmpty()) return
        val entries = songs.map { Entry(nextEntryKey++, it) }
        originalEntries = originalEntries + entries
        displayedEntries = displayedEntries + if (isShuffled) entries.shuffled() else entries
        publishItems()
    }

    fun addToQueue(
        songs: List<SongItem>,
        preventDuplicates: Boolean = false,
        insertIndex: Int? = null,
    ) {
        var insertAt = (insertIndex ?: displayedEntries.size).coerceIn(0, displayedEntries.size)
        if (preventDuplicates) {
            val songIds = songs.mapTo(mutableSetOf()) { it.id }
            val current = displayedEntries.getOrNull(_currentIndex.value)
            insertAt -= displayedEntries.take(insertAt).count { it !== current && it.song.id in songIds }
            removeSongs(songIds, keepCurrent = true)
        }
        val currentId = currentItem()?.id
        val newSongs = if (preventDuplicates) songs.distinctBy { it.id }.filterNot { it.id == currentId } else songs
        if (newSongs.isEmpty()) return
        val entries = newSongs.map { Entry(nextEntryKey++, it) }
        displayedEntries = displayedEntries.toMutableList().apply { addAll(insertAt, entries) }
        originalEntries = originalEntries.toMutableList().apply { addAll(if (isShuffled) size else insertAt, entries) }
        publishItems(_currentIndex.value + if (insertAt <= _currentIndex.value) entries.size else 0)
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
        val current = displayedEntries.getOrNull(_currentIndex.value)
        val newSongs = if (preventDuplicates) songs.distinctBy { it.id }.filterNot { it.id == current?.song?.id } else songs
        if (newSongs.isEmpty()) return
        val entries = newSongs.map { Entry(nextEntryKey++, it) }
        val insertAt = (_currentIndex.value + 1).coerceIn(0, displayedEntries.size)
        val originalInsertAt = if (isShuffled) originalEntries.indexOf(current) + 1 else insertAt
        displayedEntries = displayedEntries.toMutableList().apply { addAll(insertAt, entries) }
        originalEntries = originalEntries.toMutableList().apply { addAll(originalInsertAt, entries) }
        publishItems()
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
        if (from !in displayedEntries.indices || to !in displayedEntries.indices) return
        if (from == to && updatedItem == null) return
        val current = displayedEntries.getOrNull(_currentIndex.value)
        val moved = displayedEntries[from]
        if (updatedItem != null) moved.song = updatedItem
        displayedEntries = displayedEntries.toMutableList().apply { add(to, removeAt(from)) }
        if (!isShuffled) originalEntries = displayedEntries
        publishItems(displayedEntries.indexOf(current))
    }

    fun updateItems(updates: Map<Int, SongItem>) {
        if (updates.isEmpty()) return
        updates.forEach { (index, song) -> displayedEntries.getOrNull(index)?.song = song }
        publishItems()
    }

    fun replaceUpcomingQueue(songs: List<SongItem>) {
        val prefix = displayedEntries.take((_currentIndex.value + 1).coerceAtLeast(0))
        val retained = prefix.toSet()
        val entries = songs.map { Entry(nextEntryKey++, it) }
        displayedEntries = prefix + entries
        originalEntries = originalEntries.filter { it in retained } + entries
        publishItems()
    }

    fun removeAt(indices: Set<Int>): QueueRemoval? {
        val validIndices = indices.filter { it in displayedEntries.indices }.sorted()
        if (validIndices.isEmpty()) return null
        val previousCurrentIndex = _currentIndex.value
        val originalIndices = originalEntries.withIndex().associate { it.value to it.index }
        val removedEntries = validIndices.map(displayedEntries::get).toSet()
        val removed = validIndices.map { IndexedQueueItem(it, displayedEntries[it].song) }
        val removedOriginal =
            validIndices.map { index ->
                val entry = displayedEntries[index]
                IndexedQueueItem(originalIndices.getValue(entry), entry.song)
            }
        displayedEntries = displayedEntries.filterNot { it in removedEntries }
        originalEntries = originalEntries.filterNot { it in removedEntries }
        publishItems((previousCurrentIndex - validIndices.count { it < previousCurrentIndex }).coerceIn(-1, displayedEntries.lastIndex))
        return QueueRemoval(removed, removedOriginal, previousCurrentIndex, _currentIndex.value, isShuffled)
    }

    fun removeQueueItem(index: Int) {
        removeAt(setOf(index))
    }

    fun restore(removals: List<QueueRemoval>) {
        removals.asReversed().forEach(::restore)
    }

    fun restore(removal: QueueRemoval) {
        if (removal.items.size != removal.originalItems.size) return
        val entries = removal.items.map { Entry(nextEntryKey++, it.song) }
        val restored = displayedEntries.toMutableList()
        val currentIndexBeforeRestore = _currentIndex.value
        var shiftedCurrentIndex = currentIndexBeforeRestore
        val restoredItems = if (isShuffled) removal.items else removal.originalItems
        restoredItems.withIndex().sortedBy { it.value.index }.forEach { (index, entry) ->
            val insertionIndex = entry.index.coerceIn(0, restored.size)
            restored.add(insertionIndex, entries[index])
            if (insertionIndex <= shiftedCurrentIndex) shiftedCurrentIndex++
        }
        displayedEntries = restored
        val currentIndex =
            if (isShuffled == removal.wasShuffled && currentIndexBeforeRestore == removal.currentIndexAfterRemoval) {
                removal.previousCurrentIndex
            } else {
                shiftedCurrentIndex
            }.coerceIn(-1, restored.lastIndex)
        originalEntries =
            originalEntries.toMutableList().apply {
                removal.originalItems.withIndex().sortedBy { it.value.index }.forEach { (index, entry) ->
                    add(entry.index.coerceIn(0, size), entries[index])
                }
            }
        publishItems(currentIndex)
    }

    fun removeSongs(
        songIds: Set<String>,
        keepCurrent: Boolean = true,
    ) {
        if (songIds.isEmpty()) return
        val current = displayedEntries.getOrNull(_currentIndex.value)
        val removed = displayedEntries.filter { it.song.id in songIds && (!keepCurrent || it !== current) }.toSet()
        if (removed.isEmpty()) return
        displayedEntries = displayedEntries.filterNot { it in removed }
        originalEntries = originalEntries.filterNot { it in removed }
        publishItems(displayedEntries.indexOf(current))
    }

    fun restoreShuffleMode(enabled: Boolean) {
        isShuffled = enabled && displayedEntries.isNotEmpty()
        publishSnapshot()
    }

    fun toggleShuffle() {
        if (displayedEntries.isEmpty()) return
        val current = displayedEntries.getOrNull(_currentIndex.value)
        isShuffled = !isShuffled
        displayedEntries =
            if (isShuffled) {
                listOfNotNull(current) + originalEntries.filterNot { it === current }.shuffled()
            } else {
                originalEntries
            }
        publishItems(if (isShuffled) 0 else originalEntries.indexOf(current))
    }

    private fun publishItems(index: Int = _currentIndex.value) {
        val entries = displayedEntries.map { it.publish() }
        _items.value = entries.map { it.song }
        _currentIndex.value = index
        _state.value = MusicQueueState(entries, index)
        val originalIndices = originalEntries.withIndex().associate { it.value to it.index }
        _snapshots.value =
            MusicQueueSnapshot(
                displayedItems = _items.value,
                originalItems = originalEntries.map { it.song },
                originalIndices = displayedEntries.map(originalIndices::getValue),
                currentIndex = index,
                isShuffled = isShuffled,
                recommendationsSongsOnly = recommendationsSongsOnly,
            )
    }

    private fun publishSnapshot() {
        _snapshots.value = _snapshots.value.copy(currentIndex = _currentIndex.value, isShuffled = isShuffled)
    }
}

private fun <T> List<T>.hasSameOccurrencesAs(other: List<T>): Boolean =
    size == other.size && groupingBy { it }.eachCount() == other.groupingBy { it }.eachCount()

@Serializable
data class MusicQueueSnapshot(
    val displayedItems: List<SongItem> = emptyList(),
    val originalItems: List<SongItem> = emptyList(),
    val currentIndex: Int = -1,
    val isShuffled: Boolean = false,
    val originalIndices: List<Int> = emptyList(),
    val recommendationsSongsOnly: Boolean = false,
) {
    fun forRestore(rememberShuffle: Boolean): MusicQueueSnapshot {
        val canonical = originalItems.takeIf { it.hasSameOccurrencesAs(displayedItems) } ?: displayedItems
        val indices =
            originalIndices.takeIf { indices ->
                canonical === originalItems && indices.size == displayedItems.size &&
                    indices.toSet().size == canonical.size &&
                    indices.indices.all { canonical.getOrNull(indices[it]) == displayedItems[it] }
            } ?: run {
                // Legacy snapshots cannot distinguish equal occurrences without the canonical permutation.
                val occurrences = canonical.withIndex().groupBy({ it.value }, { it.index }).mapValues { ArrayDeque(it.value) }
                displayedItems.map { occurrences.getValue(it).removeFirst() }
            }
        val index = currentIndex.coerceIn(-1, displayedItems.lastIndex)
        if (!rememberShuffle && isShuffled && displayedItems.isNotEmpty()) {
            return copy(
                displayedItems = canonical,
                originalItems = canonical,
                originalIndices = canonical.indices.toList(),
                currentIndex = indices.getOrNull(index) ?: -1,
                isShuffled = false,
            )
        }
        return copy(
            originalItems = canonical,
            originalIndices = indices,
            currentIndex = index,
            isShuffled =
                isShuffled && displayedItems.isNotEmpty(),
        )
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
    val wasShuffled: Boolean,
)
