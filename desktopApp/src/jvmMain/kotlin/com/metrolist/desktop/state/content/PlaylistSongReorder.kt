package com.metrolist.desktop.state.content

import com.metrolist.shared.api.playlistSongs
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem

internal data class PlaylistSongReorder(
    val sections: Map<String, List<YTItem>>,
    val setVideoId: String,
    val successorSetVideoId: String?,
)

internal fun Map<String, List<YTItem>>.reorderPlaylistSong(
    song: SongItem,
    target: SongItem,
    afterTarget: Boolean,
): PlaylistSongReorder? {
    val setVideoId = song.playlistSetVideoId ?: return null
    val targetSetVideoId = target.playlistSetVideoId ?: return null
    if (setVideoId == targetSetVideoId) return null
    val songs = playlistSongs().toMutableList()
    val from = songs.indexOfFirst { it.playlistSetVideoId == setVideoId }
    if (from < 0 || songs.none { it.playlistSetVideoId == targetSetVideoId }) return null
    val moving = songs.removeAt(from)
    val targetIndex = songs.indexOfFirst { it.playlistSetVideoId == targetSetVideoId }
    val insertionIndex = targetIndex + if (afterTarget) 1 else 0
    songs.add(insertionIndex, moving)
    val sections = filterKeys { it.equals("header", ignoreCase = true) || it.contains("suggest", ignoreCase = true) }
    return PlaylistSongReorder(
        sections = sections + ("songs" to songs),
        setVideoId = setVideoId,
        successorSetVideoId = songs.getOrNull(insertionIndex + 1)?.playlistSetVideoId,
    )
}
