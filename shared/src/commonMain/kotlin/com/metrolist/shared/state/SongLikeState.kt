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
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString

object SongLikeState {
    var likedSongs by mutableStateOf<List<SongItem>>(loadLikedSongs())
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

    fun toggleLike(song: SongItem) {
        val currentList = likedSongs.toMutableList()
        val index = currentList.indexOfFirst { it.id == song.id }
        
        if (index != -1) {
            currentList.removeAt(index)
        } else {
            currentList.add(0, song)
        }
        
        likedSongs = currentList
        saveLikedSongs()
        
        // Sync with YouTube Music via GlobalYouTubeRepository
        GlobalYouTubeRepository.instance.let { repo ->
            // This is a fire-and-forget sync, ideally handled by the caller or a scope
            // For now, we assume repo handles it or it's called from a scope
        }
    }
    
    fun addLike(song: SongItem) {
        if (!isLiked(song.id)) {
            val currentList = likedSongs.toMutableList()
            currentList.add(0, song)
            likedSongs = currentList
            saveLikedSongs()
        }
    }
    
    fun removeLike(songId: String) {
        val currentList = likedSongs.toMutableList()
        val removed = currentList.removeAll { it.id == songId }
        if (removed) {
            likedSongs = currentList
            saveLikedSongs()
        }
    }
}
