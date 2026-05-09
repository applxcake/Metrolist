/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.model.AlbumItem

object AlbumLikeState {
    var likedAlbumsCache: MutableMap<String, Boolean> by mutableStateOf(mutableMapOf())

    fun isAlbumLiked(albumId: String): Boolean = likedAlbumsCache[albumId] ?: false

    fun toggleAlbumLike(album: AlbumItem) {
        val current = likedAlbumsCache[album.id] ?: false
        likedAlbumsCache[album.id] = !current
    }

    fun getLikedAlbums(): List<AlbumItem> = emptyList()
}
