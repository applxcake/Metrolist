package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MusicQueue {
    private val _songs = MutableStateFlow<List<SongItem>>(emptyList())
    val songs: StateFlow<List<SongItem>> = _songs.asStateFlow()

    private val _currentIndex = MutableStateFlow(-1)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    fun setQueue(songs: List<SongItem>, startIndex: Int = 0) {
        _songs.value = songs
        _currentIndex.value = startIndex.coerceIn(-1, songs.size - 1)
    }

    fun addToQueue(song: SongItem, playNext: Boolean = false) {
        val currentList = _songs.value.toMutableList()
        if (playNext && _currentIndex.value >= 0) {
            currentList.add(_currentIndex.value + 1, song)
        } else {
            currentList.add(song)
        }
        _songs.value = currentList
    }

    fun removeQueueItem(index: Int) {
        val currentList = _songs.value.toMutableList()
        if (index in currentList.indices) {
            currentList.removeAt(index)
            _songs.value = currentList
            if (_currentIndex.value >= index) {
                _currentIndex.value = (_currentIndex.value - 1).coerceAtLeast(-1)
            }
        }
    }

    fun next(): SongItem? {
        val nextIndex = _currentIndex.value + 1
        if (nextIndex in _songs.value.indices) {
            _currentIndex.value = nextIndex
            return _songs.value[nextIndex]
        }
        return null
    }

    fun previous(): SongItem? {
        val prevIndex = _currentIndex.value - 1
        if (prevIndex in _songs.value.indices) {
            _currentIndex.value = prevIndex
            return _songs.value[prevIndex]
        }
        return null
    }

    fun skipTo(index: Int): SongItem? {
        if (index in _songs.value.indices) {
            _currentIndex.value = index
            return _songs.value[index]
        }
        return null
    }

    fun currentSong(): SongItem? = _songs.value.getOrNull(_currentIndex.value)
}
