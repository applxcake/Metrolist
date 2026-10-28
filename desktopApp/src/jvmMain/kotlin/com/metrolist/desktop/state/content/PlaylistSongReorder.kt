package com.metrolist.desktop.state.content

import com.metrolist.shared.api.playlistSongs
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem

internal data class PlaylistSongReorder(
    val sections: Map<String, List<YTItem>>,
    val setVideoId: String?,
    val successorSetVideoId: String?,
    val localMappingId: Int? = null,
    val successorLocalMappingId: Int? = null,
)

internal fun Map<String, List<YTItem>>.reorderPlaylistSong(
    song: SongItem,
    target: SongItem,
    afterTarget: Boolean,
): PlaylistSongReorder? {
    val local = song.playlistLocalMappingId != null

    fun SongItem.matches(other: SongItem): Boolean =
        if (local) playlistLocalMappingId == other.playlistLocalMappingId else playlistSetVideoId == other.playlistSetVideoId
    if (local) {
        if (target.playlistLocalMappingId == null) return null
    } else if (song.playlistSetVideoId == null || target.playlistSetVideoId == null) {
        return null
    }
    if (song.matches(target)) return null
    val songs = playlistSongs().toMutableList()
    val from = songs.indexOfFirst { it.matches(song) }
    if (from < 0 || songs.none { it.matches(target) }) return null
    val moving = songs.removeAt(from)
    val targetIndex = songs.indexOfFirst { it.matches(target) }
    val insertionIndex = targetIndex + if (afterTarget) 1 else 0
    songs.add(insertionIndex, moving)
    val sections = filterKeys { it.equals("header", ignoreCase = true) || it.contains("suggest", ignoreCase = true) }
    return PlaylistSongReorder(
        sections = sections + ("songs" to songs),
        setVideoId = song.playlistSetVideoId,
        localMappingId = song.playlistLocalMappingId,
        successorLocalMappingId = songs.getOrNull(insertionIndex + 1)?.playlistLocalMappingId,
        successorSetVideoId = songs.getOrNull(insertionIndex + 1)?.playlistSetVideoId,
    )
}
