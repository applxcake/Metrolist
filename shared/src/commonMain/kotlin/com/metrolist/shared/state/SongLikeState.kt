/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

object SongLikeState {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    var likedSongs by mutableStateOf(loadLikedSongs())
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
            val jsonString = Json.encodeToString(likedSongs)
            Settings.shared.likedSongsJson = jsonString
            
            // Also sync likedSongIds for compatibility with other components
            Settings.shared.likedSongIds = likedSongs.joinToString(",") { it.id }
        } catch (_: Exception) {
        }
    }

    fun isLiked(songId: String): Boolean = likedSongs.any { it.id == songId }

    fun replaceLikesFromRemote(songs: List<SongItem>) {
        likedSongs = songs.distinctBy { it.id }
        saveLikedSongs()
    }

    fun toggleLike(song: SongItem): Boolean {
        val currentList = likedSongs.toMutableList()
        val index = currentList.indexOfFirst { it.id == song.id }
        val liked = index == -1

        if (liked) {
            currentList.add(0, song)
        } else {
            currentList.removeAt(index)
        }

        likedSongs = currentList
        saveLikedSongs()
        syncLike(song.id, liked)
        return liked
    }

    fun addLike(song: SongItem): Boolean {
        if (!isLiked(song.id)) {
            val currentList = likedSongs.toMutableList()
            currentList.add(0, song)
            likedSongs = currentList
            saveLikedSongs()
            syncLike(song.id, liked = true)
            return true
        }
        return false
    }

    fun removeLike(songId: String): Boolean {
        val currentList = likedSongs.toMutableList()
        val removed = currentList.removeAll { it.id == songId }
        if (removed) {
            likedSongs = currentList
            saveLikedSongs()
            syncLike(songId, liked = false)
        }
        return removed
    }

    private fun syncLike(
        songId: String,
        liked: Boolean,
    ) {
        scope.launch {
            if (liked) {
                GlobalYouTubeRepository.instance.likeVideo(songId)
            } else {
                GlobalYouTubeRepository.instance.unlikeVideo(songId)
            }
        }
    }
}
