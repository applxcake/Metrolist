/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.state

import androidx.compose.runtime.mutableStateMapOf
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.AlbumEntity
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.core.context.GlobalContext
import kotlin.time.Clock

object AlbumLikeState {
    val likedAlbumsCache = mutableStateMapOf<String, Boolean>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun isAlbumLiked(albumId: String): Boolean = likedAlbumsCache[albumId] ?: false

    fun toggleAlbumLike(
        album: AlbumItem,
        songs: List<SongItem> = emptyList(),
    ) {
        val current = likedAlbumsCache[album.id] ?: false
        val nextState = !current
        likedAlbumsCache[album.id] = nextState

        scope.launch(Dispatchers.IO) {
            runCatching {
                val db = GlobalContext.get().get<MusicDatabase>()
                val dao = db.dao()
                val existing = dao.album(album.id).first()?.album
                val bookmarkedAt = if (nextState) Clock.System.now().toLocalDateTime(TimeZone.UTC) else null
                dao.upsert(
                    (
                        existing ?: AlbumEntity(
                            id = album.id,
                            playlistId = album.playlistId,
                            title = album.title,
                            year = album.year?.toIntOrNull(),
                            thumbnailUrl = album.thumbnail,
                            songCount = songs.size,
                            duration = songs.sumOf { it.duration ?: 0L }.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                            explicit = album.isExplicit,
                        )
                    ).copy(bookmarkedAt = bookmarkedAt),
                )
            }
        }
    }

    fun syncAlbumLikedState(albumId: String) {
        scope.launch(Dispatchers.IO) {
            runCatching {
                val db = GlobalContext.get().get<MusicDatabase>()
                val isBookmarked =
                    db
                        .dao()
                        .album(albumId)
                        .first()
                        ?.album
                        ?.bookmarkedAt != null
                likedAlbumsCache[albumId] = isBookmarked
            }
        }
    }

    fun getLikedAlbums(): List<AlbumItem> = emptyList()
}
