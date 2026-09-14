/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.api.playlistSongs
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.logging.YtLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

object SongLikeState {
    private const val TAG = "SongLikeState"
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val _newLikes = MutableSharedFlow<SongItem>(extraBufferCapacity = 16)
    private val _likedSongsFlow = MutableStateFlow(loadLikedSongs())
    private val remoteSyncMutex = Mutex()
    val newLikes = _newLikes.asSharedFlow()
    val likedSongsFlow: StateFlow<List<SongItem>> = _likedSongsFlow.asStateFlow()

    var likedSongs by mutableStateOf(_likedSongsFlow.value)
        private set

    var dislikedSongIds by mutableStateOf(loadDislikedSongIds())
        private set

    private fun loadLikedSongs(): List<SongItem> {
        val jsonString = Settings.shared.likedSongsJson
        return try {
            Json.decodeFromString<List<SongItem>>(jsonString)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveLikedSongs() {
        try {
            val songs = _likedSongsFlow.value
            val jsonString = Json.encodeToString(songs)
            Settings.shared.likedSongsJson = jsonString

            // Also sync likedSongIds for compatibility with other components
            Settings.shared.likedSongIds = songs.joinToString(",") { it.id }
        } catch (_: Exception) {
        }
    }

    private fun updateLikedSongs(songs: List<SongItem>) {
        _likedSongsFlow.value = songs
        likedSongs = songs
    }

    private fun loadDislikedSongIds(): Set<String> =
        Settings.shared.dislikedSongIds
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()

    private fun saveDislikedSongIds() {
        Settings.shared.dislikedSongIds = dislikedSongIds.joinToString(",")
    }

    fun isLiked(songId: String): Boolean = songId.isNotBlank() && likedSongs.any { it.id == songId }

    fun isDisliked(songId: String): Boolean = songId.isNotBlank() && songId in dislikedSongIds

    fun replaceLikesFromRemote(
        songs: List<SongItem>,
        localSnapshot: List<SongItem> = _likedSongsFlow.value,
    ) {
        updateLikedSongs(reconcileLikedSongsAfterRefresh(localSnapshot, _likedSongsFlow.value, songs))
        saveLikedSongs()
    }

    fun moveLike(
        songId: String,
        targetSongId: String,
    ) {
        val reordered = moveLikedSong(_likedSongsFlow.value, songId, targetSongId)
        if (reordered != _likedSongsFlow.value) {
            updateLikedSongs(reordered)
            saveLikedSongs()
        }
    }

    fun refreshLikesFromRemoteAsync() {
        scope.launch {
            if (!remoteSyncMutex.tryLock()) return@launch
            try {
                val localSnapshot = _likedSongsFlow.value
                val remoteSongs =
                    withContext(Dispatchers.Default) {
                        if (!GlobalYouTubeRepository.instance.isYouTubeHistoryAvailable()) {
                            null
                        } else {
                            GlobalYouTubeRepository.instance
                                .getPlaylist("VLLM")
                                .takeIf { it.isNotEmpty() }
                                ?.playlistSongs()
                        }
                    }
                if (remoteSongs != null) {
                    replaceLikesFromRemote(remoteSongs, localSnapshot)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                YtLogger.w(TAG, "Unable to refresh liked songs")
            } finally {
                remoteSyncMutex.unlock()
            }
        }
    }

    fun toggleLike(song: SongItem): Boolean {
        val currentList = _likedSongsFlow.value.toMutableList()
        val index = currentList.indexOfFirst { it.id == song.id }
        val liked = index == -1

        if (liked) {
            currentList.add(0, song)
            removeDislike(song.id, sync = false)
        } else {
            currentList.removeAt(index)
        }

        updateLikedSongs(currentList)
        saveLikedSongs()
        syncLike(song.id, liked)
        if (liked) _newLikes.tryEmit(song)
        return liked
    }

    fun addLike(song: SongItem): Boolean {
        if (!isLiked(song.id)) {
            val currentList = _likedSongsFlow.value.toMutableList()
            currentList.add(0, song)
            updateLikedSongs(currentList)
            removeDislike(song.id, sync = false)
            saveLikedSongs()
            syncLike(song.id, liked = true)
            _newLikes.tryEmit(song)
            return true
        }
        return false
    }

    fun addLikes(songs: List<SongItem>) {
        val currentList = _likedSongsFlow.value.toMutableList()
        val existingIds = currentList.mapTo(HashSet()) { it.id }
        val toAdd = songs.filter { existingIds.add(it.id) }
        if (toAdd.isNotEmpty()) {
            currentList.addAll(0, toAdd)
            updateLikedSongs(currentList)
            saveLikedSongs()
        }
    }

    fun appendLikes(songs: List<SongItem>) {
        val currentList = _likedSongsFlow.value.toMutableList()
        val existingIds = currentList.mapTo(HashSet()) { it.id }
        val toAdd = songs.filter { existingIds.add(it.id) }
        if (toAdd.isNotEmpty()) {
            currentList.addAll(toAdd)
            updateLikedSongs(currentList)
            saveLikedSongs()
        }
    }

    fun removeLike(songId: String): Boolean {
        val currentList = _likedSongsFlow.value.toMutableList()
        val removed = currentList.removeAll { it.id == songId }
        if (removed) {
            updateLikedSongs(currentList)
            saveLikedSongs()
            syncLike(songId, liked = false)
        }
        return removed
    }

    fun dislike(song: SongItem): Boolean {
        if (song.id.isBlank()) return false
        if (isDisliked(song.id)) return false

        updateLikedSongs(_likedSongsFlow.value.filterNot { it.id == song.id })
        saveLikedSongs()

        dislikedSongIds = dislikedSongIds + song.id
        saveDislikedSongIds()
        BlockedContent.rememberDislikedSong(song)
        syncDislike(song.id, disliked = true)
        return true
    }

    fun toggleDislike(song: SongItem): Boolean {
        if (isDisliked(song.id)) {
            removeDislike(song.id)
            return false
        }
        return dislike(song)
    }

    fun removeDislike(
        songId: String,
        sync: Boolean = true,
    ): Boolean {
        if (songId.isBlank() || !isDisliked(songId)) return false
        dislikedSongIds = dislikedSongIds - songId
        saveDislikedSongIds()
        BlockedContent.unblockSong(songId)
        if (sync) syncDislike(songId, disliked = false)
        return true
    }

    private fun syncLike(
        songId: String,
        liked: Boolean,
    ) {
        syncVote {
            if (liked) {
                GlobalYouTubeRepository.instance.likeVideo(songId)
            } else {
                GlobalYouTubeRepository.instance.unlikeVideo(songId)
            }
        }
    }

    private fun syncDislike(
        songId: String,
        disliked: Boolean,
    ) {
        syncVote {
            if (disliked) {
                GlobalYouTubeRepository.instance.dislikeVideo(songId)
            } else {
                GlobalYouTubeRepository.instance.unlikeVideo(songId)
            }
        }
    }

    private fun syncVote(request: suspend () -> Unit) {
        scope.launch {
            val isAvailable =
                runCatching {
                    GlobalYouTubeRepository.instance.isYouTubeHistoryAvailable()
                }.getOrDefault(false)
            if (!isAvailable) return@launch
            try {
                request()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                YtLogger.w(TAG, "Unable to sync song vote")
            }
        }
    }
}

fun reconcileLikedSongs(
    localSongs: List<SongItem>,
    remoteSongs: List<SongItem>,
): List<SongItem> {
    val remote = remoteSongs.distinctBy { it.id }
    val remoteById = remote.associateBy { it.id }
    val retained = localSongs.mapNotNull { remoteById[it.id] }.distinctBy { it.id }
    val retainedIds = retained.mapTo(mutableSetOf()) { it.id }
    return remote.filterNot { it.id in retainedIds } + retained
}

fun reconcileLikedSongsAfterRefresh(
    localSnapshot: List<SongItem>,
    currentLocalSongs: List<SongItem>,
    remoteSongs: List<SongItem>,
): List<SongItem> {
    val snapshotIds = localSnapshot.mapTo(mutableSetOf(), SongItem::id)
    val currentIds = currentLocalSongs.mapTo(mutableSetOf(), SongItem::id)
    val locallyRemovedIds = snapshotIds - currentIds
    val locallyAdded = currentLocalSongs.filter { it.id !in snapshotIds }
    return reconcileLikedSongs(currentLocalSongs, remoteSongs.filterNot { it.id in locallyRemovedIds } + locallyAdded)
}

fun moveLikedSong(
    songs: List<SongItem>,
    songId: String,
    targetSongId: String,
): List<SongItem> {
    val fromIndex = songs.indexOfFirst { it.id == songId }
    val toIndex = songs.indexOfFirst { it.id == targetSongId }
    if (fromIndex < 0 || toIndex < 0 || fromIndex == toIndex) return songs
    return songs.toMutableList().apply {
        add(toIndex, removeAt(fromIndex))
    }
}
