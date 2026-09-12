/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.state

import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.AlbumEntity
import com.metrolist.shared.db.withDatabaseTransaction
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.mp.KoinPlatform
import kotlin.time.Clock

object AlbumLikeState {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun albumLiked(albumId: String): Flow<Boolean> =
        KoinPlatform
            .getKoin()
            .get<MusicDatabase>()
            .dao()
            .album(albumId)
            .map { it?.album?.bookmarkedAt != null }

    fun toggleAlbumLike(
        album: AlbumItem,
        songs: List<SongItem>,
    ) {
        scope.launch(Dispatchers.Default) {
            runCatching {
                val db = KoinPlatform.getKoin().get<MusicDatabase>()
                db.toggleAlbumLiked(album, songs)
            }
        }
    }
}

internal suspend fun MusicDatabase.toggleAlbumLiked(
    album: AlbumItem,
    songs: List<SongItem>,
) = withDatabaseTransaction {
    val dao = dao()
    val existing = dao.album(album.id).first()?.album
    val duration = songs.sumOf { it.duration?.coerceIn(0L, Int.MAX_VALUE.toLong()) ?: 0L }.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    val entity =
        existing ?: AlbumEntity(
            id = album.id,
            playlistId = album.playlistId,
            title = album.title,
            year = album.year?.toIntOrNull(),
            thumbnailUrl = album.thumbnail,
            songCount = songs.size,
            duration = duration,
            explicit = album.isExplicit,
        )
    dao.upsert(
        entity.copy(
            songCount = entity.songCount.takeIf { it > 0 } ?: songs.size,
            duration = entity.duration.takeIf { it > 0 } ?: duration,
            bookmarkedAt = if (entity.bookmarkedAt == null) Clock.System.now().toLocalDateTime(TimeZone.UTC) else null,
        ),
    )
}
