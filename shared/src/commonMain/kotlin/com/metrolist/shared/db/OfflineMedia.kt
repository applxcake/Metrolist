package com.metrolist.shared.db

import com.metrolist.shared.db.entities.Song
import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.albums
import com.metrolist.shared.generated.resources.songs
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistPageResult
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.YTItem
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.getString

internal fun Song.isAvailableOffline(availableSongIds: Set<String>?): Boolean =
    song.isLocal || if (availableSongIds != null) id in availableSongIds else song.isDownloaded || song.isCached

suspend fun MusicDatabase.loadOfflineArtist(
    artistId: String,
    availableSongIds: Set<String>? = null,
): ArtistPageResult? {
    val dao = dao()
    val artist = dao.getArtistById(artistId) ?: return null
    val songs = dao.storedArtistSongs(artistId).first().filter { it.isAvailableOffline(availableSongIds) }
    if (songs.isEmpty()) return null
    val albums =
        songs
            .mapNotNull { it.song.albumId }
            .distinct()
            .mapNotNull { loadOfflineAlbum(it, availableSongIds)?.album }
    return ArtistPageResult(
        buildMap {
            put(
                "header",
                listOf(
                    ArtistItem(
                        artistId,
                        artist.name,
                        artist.thumbnailUrl,
                        channelId = artist.channelId,
                        isSubscribed =
                            artist.bookmarkedAt != null,
                    ),
                ),
            )
            put(getString(Res.string.songs), songs.map { it.toSongItem() })
            if (albums.isNotEmpty()) put(getString(Res.string.albums), albums)
        },
    )
}

suspend fun MusicDatabase.loadOfflinePlaylist(
    playlistId: String,
    availableSongIds: Set<String>? = null,
): Map<String, List<YTItem>>? {
    val dao = dao()
    val playlist = dao.findPlaylistEntity(playlistId) ?: dao.findPlaylistEntity(playlistId.removePrefix("VL")) ?: return null
    val songs =
        dao
            .playlistSongs(playlist.id)
            .first()
            .map { it.song }
            .filter { it.isAvailableOffline(availableSongIds) }
    if (songs.isEmpty()) return null
    return mapOf(
        "header" to
            listOf(
                PlaylistItem(
                    playlistId,
                    playlist.name,
                    playlist.thumbnailUrl,
                    isEditable = playlist.isEditable,
                    isLocal = playlist.isLocal,
                ),
            ),
        getString(Res.string.songs) to songs.map { it.toSongItem() },
    )
}

suspend fun MusicDatabase.searchOfflineMedia(
    query: String,
    availableSongIds: Set<String>? = null,
): List<YTItem> {
    if (query.isBlank()) return emptyList()
    val dao = dao()
    val songs = dao.storedSearchSongs(query).first().filter { it.isAvailableOffline(availableSongIds) }
    val albums =
        songs
            .mapNotNull { it.song.albumId }
            .distinct()
            .mapNotNull { loadOfflineAlbum(it, availableSongIds)?.album }
            .filter {
                it.title.contains(query, ignoreCase = true) || it.artists.any { artist -> artist.name.contains(query, ignoreCase = true) }
            }
    val artists =
        songs
            .flatMap { it.orderedArtists }
            .distinctBy { it.id }
            .filter { it.name.contains(query, ignoreCase = true) }
            .map { ArtistItem(it.id, it.name, it.thumbnailUrl, channelId = it.channelId, isSubscribed = it.bookmarkedAt != null) }
    val playlists =
        dao
            .allPlaylists()
            .first()
            .filter { it.name.contains(query, ignoreCase = true) }
            .mapNotNull { loadOfflinePlaylist(it.id, availableSongIds)?.get("header")?.firstOrNull() }
    return songs.map { it.toSongItem() } + albums + artists + playlists
}
