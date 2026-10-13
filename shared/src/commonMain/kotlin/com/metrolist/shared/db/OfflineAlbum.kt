package com.metrolist.shared.db

import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.AlbumPage
import com.metrolist.shared.model.ArtistTiny
import kotlinx.coroutines.flow.first

suspend fun MusicDatabase.loadOfflineAlbum(
    albumId: String,
    availableSongIds: Set<String>? = null,
): AlbumPage? {
    val dao = dao()
    val stored = dao.album(albumId).first()
    val songs =
        dao.storedAlbumSongs(albumId).first().filter {
            it.isAvailableOffline(availableSongIds)
        }
    if (songs.isEmpty()) return null
    val album = stored?.album
    val title = album?.title ?: songs.first().song.albumName ?: return null
    return AlbumPage(
        album =
            AlbumItem(
                id = albumId,
                title = title,
                thumbnail = album?.thumbnailUrl ?: songs.first().song.thumbnailUrl,
                artists =
                    (stored?.artists?.takeIf { it.isNotEmpty() } ?: songs.first().orderedArtists).map {
                        ArtistTiny(
                            it.id,
                            it.name,
                            it.thumbnailUrl,
                        )
                    },
                year = album?.year?.toString(),
                playlistId = album?.playlistId,
                isExplicit = album?.explicit ?: songs.any { it.song.explicit },
                songCount = album?.songCount?.takeIf { it > 0 },
                duration = album?.duration?.takeIf { it > 0 }?.toLong(),
            ),
        songs = songs.map { it.toSongItem() },
    )
}
