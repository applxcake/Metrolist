package com.metrolist.shared.db

import com.metrolist.shared.db.entities.AlbumEntity
import com.metrolist.shared.db.entities.SongAlbumMap
import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.AlbumPage
import com.metrolist.shared.model.ArtistTiny
import kotlinx.coroutines.flow.first

suspend fun MusicDatabase.loadStoredAlbum(albumId: String): AlbumPage? {
    val stored = dao().album(albumId).first()
    val songs = dao().storedAlbumSongs(albumId).first()
    if (songs.isEmpty()) return null
    val album = stored?.album
    val title = album?.title ?: songs.first().song.albumName ?: return null
    return AlbumPage(
        album =
            AlbumItem(
                id = albumId,
                title = title,
                thumbnail = album?.thumbnailUrl ?: songs.first().thumbnailUrl,
                artists =
                    (stored?.artists?.takeIf { it.isNotEmpty() } ?: songs.first().orderedArtists).map {
                        ArtistTiny(it.id, it.name, it.thumbnailUrl)
                    },
                year = album?.year?.toString(),
                playlistId = album?.playlistId,
                isExplicit = album?.explicit ?: songs.any { it.song.explicit },
                songCount = album?.songCount,
            ),
        songs = songs.map { it.toSongItem() },
    )
}

suspend fun MusicDatabase.storeAlbumPage(page: AlbumPage) {
    withDatabaseTransaction {
        val album = page.album
        val existing = dao().album(album.id).first()?.album
        val complete = page.playlistPage?.hasMore != true
        dao().upsert(
            (existing ?: AlbumEntity(id = album.id, title = album.title, songCount = 0, duration = 0)).copy(
                title = album.title,
                thumbnailUrl = album.thumbnail ?: existing?.thumbnailUrl,
                playlistId = album.playlistId ?: existing?.playlistId,
                year = album.year?.toIntOrNull() ?: existing?.year,
                explicit = album.isExplicit,
                songCount = if (complete) page.songs.size else album.songCount ?: existing?.songCount ?: 0,
                duration =
                    if (complete) {
                        page.songs
                            .sumOf { it.duration ?: 0L }
                            .coerceIn(0L, Int.MAX_VALUE.toLong())
                            .toInt()
                    } else {
                        existing?.duration
                            ?: 0
                    },
            ),
        )
        page.songs.forEachIndexed { index, song ->
            dao().upsertHistorySong(song)
            dao().upsert(SongAlbumMap(song.id, album.id, index))
        }
    }
}
