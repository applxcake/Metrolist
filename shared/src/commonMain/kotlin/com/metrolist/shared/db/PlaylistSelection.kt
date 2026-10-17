package com.metrolist.shared.db

import com.metrolist.shared.db.entities.Playlist
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.model.PlaylistItem

fun List<PlaylistEntity>.selectablePlaylists(): List<PlaylistEntity> =
    filter { it.isEditable && it.bookmarkedAt != null && !it.isSystemPlaylist() }
        .distinctBy { it.browseId?.removePrefix("VL") ?: it.id }

fun List<PlaylistEntity>.selectablePlaylistItems(signedIn: Boolean): List<PlaylistItem> =
    selectablePlaylists()
        .filter { signedIn || it.isLocal || it.browseId == null }
        .map {
            PlaylistItem(
                id = it.browseId ?: it.id,
                title = it.name,
                thumbnail = it.customThumbnailUrl ?: it.thumbnailUrl,
                isEditable = it.isEditable,
                isLocal = it.isLocal || it.browseId == null,
                customThumbnail = it.customThumbnailUrl,
            )
        }

fun List<Playlist>.selectablePlaylistDetails(): List<Playlist> {
    val details = associateBy { it.id }
    return map { it.playlist }.selectablePlaylists().map { details.getValue(it.id) }
}

fun List<PlaylistEntity>.localPlaylists(): List<PlaylistEntity> =
    filter { it.isEditable && it.bookmarkedAt != null && (it.isLocal || it.browseId == null) && !it.isSystemPlaylist() }
        .distinctBy { it.browseId?.removePrefix("VL") ?: it.id }

fun List<PlaylistItem>.distinctPlaylistItems(): List<PlaylistItem> = distinctBy { it.id.removePrefix("VL") }

private fun PlaylistEntity.isSystemPlaylist(): Boolean =
    id == PlaylistEntity.LIKED_PLAYLIST_ID ||
        id == PlaylistEntity.DOWNLOADED_PLAYLIST_ID ||
        id == PlaylistEntity.WEEKLY_MOST_PLAYLIST_ID ||
        id == PlaylistEntity.MONTHLY_MOST_PLAYLIST_ID
